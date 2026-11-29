package com.wasimaster.wmchroma.ui.pickers

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Okhsl
import com.wasimaster.wmchroma.engine.Okhsv
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.PlaneShaderMatrices

/**
 * The picker's planes drawn by the GPU: every pixel's colour worked out in a shader, at the
 * screen's own resolution, every frame. Nothing is rendered on the CPU, nothing is uploaded, and
 * a slider's move shows in the very frame it happens.
 *
 * The gamut's edge is anti-aliased from the colour itself: how far the pixel's colour is past the
 * edge, over how fast that changes from one pixel to the next, is its distance from the edge in
 * pixels. The sRGB fence line is drawn the same way. No path is drawn, so nothing is rasterised
 * on the CPU either.
 *
 * HCT is not here: its colours come from Material's iterative solver, which stays on the CPU.
 * Okhsl has a program of its own, so its sums neither slow the other planes down nor, on a phone
 * that cannot make it, take them along to the CPU.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class PlaneShader private constructor(private val shader: RuntimeShader) {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { shader = this@PlaneShader.shader }
    private val matrices = HashMap<Pair<Plane, Gamut>, PlaneShaderMatrices>()

    /**
     * Sets the uniforms for [plane] at [fixed] (its hue, the spectrum's saturation or Okhsl's lightness), seen
     * through the window ([u0], [v0], [zoom]) at [w] × [h] pixels. Call just before drawing with
     * [paint]: a drawing keeps the uniforms it was made with, so one shader serves two planes in a
     * cross-fade.
     */
    fun set(
        plane: Plane, fixed: Double, span: Double, gamut: Gamut, w: Float, h: Float,
        u0: Float, v0: Float, zoom: Float,
        surround: Int, fence: Int, fenceAlpha: Float, fenceWidth: Float, dashOn: Float, dashOff: Float,
    ) {
        if (plane == Plane.OKHSL) {
            val ok = okhsl ?: return
            val m = matrices.getOrPut(plane to gamut) { PlaneShaderMatrices(plane, gamut) }
            ok.setFloatUniform("size", w, h)
            ok.setFloatUniform("win", u0, v0, zoom)
            ok.setFloatUniform("okl", Okhsl.okLightness(fixed).toFloat())
            ok.setFloatUniform("labToLms", m.labToLms)
            ok.setFloatUniform("lmsToSrgb", m.lmsToSrgb)
            paint.shader = ok
            return
        }
        paint.shader = shader
        val s = shader
        s.setFloatUniform("size", w, h)
        s.setFloatUniform("win", u0, v0, zoom)
        s.setIntUniform("plane", modeOf(plane))
        val r = Math.toRadians(fixed)
        s.setFloatUniform("hcs", kotlin.math.cos(r).toFloat(), kotlin.math.sin(r).toFloat())
        s.setFloatUniform("fixedValue", fixed.toFloat())
        s.setFloatUniform("span", span.toFloat())
        val m = matrices.getOrPut(plane to gamut) { PlaneShaderMatrices(plane, gamut) }
        s.setFloatUniform("toTarget", m.toTarget)
        s.setFloatUniform("basisToSrgb", m.basisToSrgb)
        s.setFloatUniform("targetToSrgb", m.targetToSrgb)
        s.setFloatUniform("labToLms", m.labToLms)
        s.setFloatUniform("lmsToSrgb", m.lmsToSrgb)
        if (plane == Plane.OKHSV) Okhsv.cusp(fixed).let { (st, tt) -> s.setFloatUniform("cusp", st.toFloat(), tt.toFloat()) }
        else s.setFloatUniform("cusp", 1f, 1f)
        s.setColorUniform("surround", surround)
        s.setColorUniform("fence", fence)
        s.setFloatUniform("fenceAlpha", if (plane.hasEdge) fenceAlpha else 0f)
        s.setFloatUniform("fenceWidth", fenceWidth)
        // The dashed sRGB line inside a wider gamut; on an sRGB screen the line is the picture's edge.
        val wide = gamut != Gamut.SRGB
        s.setFloatUniform("srgbLine", if (wide) 1f else 0f)
        s.setFloatUniform("dash", if (wide) dashOn else 0f, dashOff)
    }

    companion object {
        /** True for the planes the shader draws. */
        fun draws(plane: Plane) = when (plane) {
            Plane.HCT -> false
            Plane.OKHSL -> okhsl != null
            else -> true
        }

        /** Okhsl's program, made when it is first asked for; null where this phone cannot make it. */
        private val okhsl: RuntimeShader? by lazy {
            runCatching { RuntimeShader(OKHSL_SRC) }
                .onFailure { android.util.Log.w("PlaneShader", "GPU Okhsl unavailable, drawing it on the CPU", it) }
                .getOrNull()
        }

        /** The shader, or null where this phone cannot make it; the CPU picture stands in. */
        fun make(): PlaneShader? = runCatching { PlaneShader(RuntimeShader(SRC)) }
            .onFailure { android.util.Log.w("PlaneShader", "GPU planes unavailable, drawing on the CPU", it) }
            .getOrNull()

        private fun modeOf(p: Plane) = when (p) {
            Plane.OKLCH -> 0
            Plane.LCH -> 1
            Plane.OKHSV -> 2
            Plane.HSV -> 3
            Plane.HSL -> 4
            Plane.SPECTRUM -> 5
            // Neither is this program's: see [draws] and [set].
            Plane.HCT, Plane.OKHSL -> 0
        }

        private const val SRC = """
uniform float2 size;
uniform float3 win;
uniform int plane;
uniform float2 hcs;
uniform float fixedValue;
uniform float span;
uniform float3x3 toTarget;
uniform float3x3 basisToSrgb;
uniform float3x3 targetToSrgb;
uniform float3x3 labToLms;
uniform float3x3 lmsToSrgb;
uniform float2 cusp;
layout(color) uniform half4 surround;
layout(color) uniform half4 fence;
uniform float fenceAlpha;
uniform float fenceWidth;
uniform float srgbLine;
uniform float2 dash;

const float KAPPA = 24389.0 / 27.0;
const float EPS_LAB = 216.0 / 24389.0;
const float WX = 0.3457 / 0.3585;
const float WZ = (1.0 - 0.3457 - 0.3585) / 0.3585;
// How far past (or inside) the gamut, in linear light, a pixel can be and still be within a few
// pixels of its edge: no channel moves anywhere near this much across one pixel of a plane.
const float NEAR = 0.08;

float labInv(float f) {
    float f3 = f * f * f;
    return f3 > EPS_LAB ? f3 : (116.0 * f - 16.0) / KAPPA;
}

// The pixel's colour in its plane's basis: OKLab's cone responses cubed, or D50 XYZ for CIE LCH.
float3 basisAt(float u, float v) {
    float c = u * span;
    if (plane == 0) {
        float3 lms = labToLms * float3(1.0 - v, c * hcs.x, c * hcs.y);
        return lms * lms * lms;
    }
    float l = (1.0 - v) * 100.0;
    float f1 = (l + 16.0) / 116.0;
    float y = l > KAPPA * EPS_LAB ? f1 * f1 * f1 : l / KAPPA;
    return float3(labInv(f1 + c * hcs.x / 500.0) * WX, y, labInv(f1 - c * hcs.y / 200.0) * WZ);
}

// How far past the gamut a linear colour is: below zero inside, by its nearest margin.
float excess(float3 c) {
    float3 e = max(-c, c - 1.0);
    return max(e.x, max(e.y, e.z));
}

float srgbDecode(float c) {
    return c <= 0.04045 ? c / 12.92 : pow((c + 0.055) / 1.055, 2.4);
}

float3 hsl(float h, float s, float l) {
    float a = s * min(l, 1.0 - l);
    float3 k = mod(float3(0.0, 8.0, 4.0) + h / 30.0, 12.0);
    return l - a * max(float3(-1.0), min(min(k - 3.0, 9.0 - k), float3(1.0)));
}

float toeInv(float x) {
    const float K1 = 0.206; const float K2 = 0.03; const float K3 = (1.0 + K1) / (1.0 + K2);
    return (x * x + K1 * x) / (K3 * (x + K2));
}

float3 okLabToSrgb(float l, float a, float b) {
    float3 lms = labToLms * float3(l, a, b);
    return lmsToSrgb * (lms * lms * lms);
}

half4 main(float2 p) {
    float du = 1.0 / (size.x * win.z);
    float dv = 1.0 / (size.y * win.z);
    float u = win.x + p.x * du;
    float v = win.y + p.y * dv;
    float3 lin;
    float cover = 1.0;
    float line = 0.0;
    if (plane <= 1) {
        float3 b = basisAt(u, v);
        float3 t = toTarget * b;
        float g = excess(t);
        lin = targetToSrgb * clamp(t, 0.0, 1.0);
        // Only near an edge does a pixel need to know how far it is: far inside it is whole, far
        // outside it is the surround, and no line passes. Most pixels stop here, at a third of the work.
        float gs = srgbLine > 0.5 ? excess(basisToSrgb * b) : g;
        bool nearEdge = abs(g) < NEAR;
        bool nearLine = fenceAlpha > 0.0 && abs(gs) < NEAR;
        float d = g;
        float ds = gs;
        if (nearEdge || nearLine) {
            // One pixel across and one down: the change over a pixel turns the excess into pixels.
            float3 bx = basisAt(u + du, v);
            float3 by = basisAt(u, v + dv);
            d = g / max(length(float2(excess(toTarget * bx) - g, excess(toTarget * by) - g)), 1e-12);
            ds = d;
            if (srgbLine > 0.5) ds = gs / max(length(float2(excess(basisToSrgb * bx) - gs, excess(basisToSrgb * by) - gs)), 1e-12);
        }
        cover = nearEdge ? clamp(0.5 - d, 0.0, 1.0) : (g < 0.0 ? 1.0 : 0.0);
        if (nearLine) {
            line = clamp(fenceWidth * 0.5 + 0.5 - abs(ds), 0.0, 1.0);
            if (dash.x > 0.0) {
                float ph = mod(p.y, dash.x + dash.y);
                line *= clamp(min(ph, dash.x - ph) + 0.5, 0.0, 1.0);
            }
        }
    } else if (plane == 2) {
        // Okhsv, as Ottosson made it: saturation across, value down.
        const float S0 = 0.5;
        float s = clamp(u, 0.0, 1.0);
        float val = clamp(1.0 - v, 0.0, 1.0);
        float k = 1.0 - S0 / cusp.x;
        float den = S0 + cusp.y - cusp.y * k * s;
        float lv = 1.0 - s * S0 / den;
        float cv = s * cusp.y * S0 / den;
        float l = val * lv;
        float c = val * cv;
        float lvt = toeInv(lv);
        float cvt = cv * lvt / lv;
        float lNew = toeInv(l);
        c = l > 0.0 ? c * lNew / l : 0.0;
        l = lNew;
        float3 top = okLabToSrgb(lvt, hcs.x * cvt, hcs.y * cvt);
        float scale = pow(1.0 / max(max(top.r, top.g), max(top.b, 1e-12)), 1.0 / 3.0);
        lin = clamp(okLabToSrgb(l * scale, hcs.x * c * scale, hcs.y * c * scale), 0.0, 1.0);
    } else {
        float3 e;
        if (plane == 3) {
            float val = 1.0 - v;
            float l = val * (1.0 - u / 2.0);
            float sl = (l <= 0.0 || l >= 1.0) ? 0.0 : (val - l) / min(l, 1.0 - l);
            e = hsl(fixedValue, sl, l);
        } else if (plane == 4) {
            e = hsl(fixedValue, u, 1.0 - v);
        } else {
            e = hsl(u * 360.0, fixedValue, 1.0 - v);
        }
        e = clamp(e, 0.0, 1.0);
        lin = float3(srgbDecode(e.r), srgbDecode(e.g), srgbDecode(e.b));
    }
    half4 colour = half4(fromLinearSrgb(half3(lin)), 1.0);
    half4 o = mix(surround, colour, half(cover));
    return mix(o, half4(fence.rgb, 1.0), half(line * fenceAlpha));
}
"""

        // Okhsl.kt's sums, a pixel at a time: hue across, saturation up, at one lightness (okl is
        // OKLab's). All of the rectangle is sRGB, so there is no edge to draw.
        private const val OKHSL_SRC = """
uniform float2 size;
uniform float3 win;
uniform float okl;
uniform float3x3 labToLms;
uniform float3x3 lmsToSrgb;

float3 okLabToSrgb(float l, float a, float b) {
    float3 lms = labToLms * float3(l, a, b);
    return lmsToSrgb * (lms * lms * lms);
}

// The largest chroma over lightness sRGB reaches at the hue (a, b), whose cone slopes are k.
float maxSaturation(float a, float b, float3 k) {
    float s = 0.0;
    float3 w = float3(0.0);
    if (-1.88170328 * a - 0.80936493 * b > 1.0) {
        s = 1.19086277 + 1.76576728 * a + 0.59662641 * b + 0.75515197 * a * a + 0.56771245 * a * b;
        w = float3(4.0767416621, -3.3077115913, 0.2309699292);
    } else if (1.81444104 * a - 1.19445276 * b > 1.0) {
        s = 0.73956515 - 0.45954404 * a + 0.08285427 * b + 0.12541070 * a * a + 0.14503204 * a * b;
        w = float3(-1.2684380046, 2.6097574011, -0.3413193965);
    } else {
        s = 1.35733652 - 0.00915799 * a - 1.15130210 * b - 0.50559606 * a * a + 0.00692167 * a * b;
        w = float3(-0.0041960863, -0.7034186147, 1.7076147010);
    }
    float3 x = float3(1.0) + k * s;
    float f = dot(w, x * x * x);
    float f1 = 3.0 * dot(w, k * x * x);
    float f2 = 6.0 * dot(w, k * k * x);
    return s - f * f1 / (f1 * f1 - 0.5 * f * f2);
}

half4 main(float2 p) {
    float u = win.x + p.x / (size.x * win.z);
    float v = win.y + p.y / (size.y * win.z);
    float s = clamp(1.0 - v, 0.0, 1.0);
    float h = radians(clamp(u, 0.0, 1.0) * 360.0);
    float a = cos(h);
    float b = sin(h);
    float c = 0.0;
    // Black and white have no chroma, and a hair from either the sums run out of digits.
    if (okl > 0.001 && okl < 0.9999) {
        float3 k = labToLms * float3(0.0, a, b);
        float sMax = maxSaturation(a, b, k);
        float3 top = okLabToSrgb(1.0, sMax * a, sMax * b);
        float lCusp = pow(1.0 / max(top.x, max(top.y, top.z)), 1.0 / 3.0);
        float tMax = lCusp * sMax / (1.0 - lCusp);
        float most = okl * sMax;
        if (okl > lCusp) {
            float t = (1.0 - okl) * tMax;
            float3 x = float3(okl) + k * t;
            float3 f = lmsToSrgb * (x * x * x) - float3(1.0);
            float3 f1 = lmsToSrgb * (k * x * x) * 3.0;
            float3 f2 = lmsToSrgb * (k * k * x) * 6.0;
            float3 r = f1 / (f1 * f1 - f * f2 * 0.5);
            float3 d = -f * r;
            float near = 1000.0;
            if (r.x >= 0.0) near = min(near, d.x);
            if (r.y >= 0.0) near = min(near, d.y);
            if (r.z >= 0.0) near = min(near, d.z);
            most = near < 1000.0 ? max(t + near, 0.000001) : t;
        }
        float bulge = most / min(okl * sMax, (1.0 - okl) * tMax);
        float sMid = 0.11516993 + 1.0 / (7.44778970 + 4.15901240 * b + a * (-2.19557347 + 1.75198401 * b + a * (-2.13704948 - 10.02301043 * b + a * (-4.24894561 + 5.38770819 * b + 4.69891013 * a))));
        float tMid = 0.11239642 + 1.0 / (1.61320320 - 0.68124379 * b + a * (0.40370612 + 0.90148123 * b + a * (-0.27087943 + 0.61223990 * b + a * (0.00299215 - 0.45399568 * b - 0.14661872 * a))));
        // Each soft minimum is worked out from the two sides' ratio: their fourth powers alone
        // would leave a float's range near black and white.
        float ma = okl * sMid;
        float mb = (1.0 - okl) * tMid;
        float mLow = min(ma, mb);
        float mr = mLow / max(ma, mb);
        float mid = 0.9 * bulge * mLow / sqrt(sqrt(1.0 + mr * mr * mr * mr));
        float za = okl * 0.4;
        float zb = (1.0 - okl) * 0.8;
        float zLow = min(za, zb);
        float zr = zLow / max(za, zb);
        float zero = zLow / sqrt(1.0 + zr * zr);
        if (s < 0.8) {
            float t = s * 1.25;
            float k1 = 0.8 * zero;
            c = t * k1 / (1.0 - (1.0 - k1 / mid) * t);
        } else {
            float t = (s - 0.8) * 5.0;
            float k1 = 0.2 * mid * mid * 1.5625 / zero;
            c = mid + t * k1 / (1.0 - (1.0 - k1 / (most - mid)) * t);
        }
    }
    float3 lin = clamp(okLabToSrgb(okl, a * c, b * c), 0.0, 1.0);
    return half4(fromLinearSrgb(half3(lin)), 1.0);
}
"""
    }
}
