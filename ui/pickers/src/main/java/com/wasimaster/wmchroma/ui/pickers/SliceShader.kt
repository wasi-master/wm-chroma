package com.wasimaster.wmchroma.ui.pickers

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import com.wasimaster.wmchroma.engine.Gamut
import com.wasimaster.wmchroma.engine.Space
import com.wasimaster.wmchroma.engine.image.Plane
import com.wasimaster.wmchroma.engine.image.PlaneShaderMatrices
import com.wasimaster.wmchroma.engine.image.Slice
import com.wasimaster.wmchroma.engine.image.Slices

/**
 * A cut through OKLCH or CIE LCH drawn by the GPU, as [PlaneShader] draws the planes: every
 * pixel's colour worked out in the shader, the gamut's edge smoothed from how far past it the
 * colour is, and the outlines of up to three gamuts drawn the same way, so a peak keeps its
 * point however sharp it is.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class SliceShader private constructor(private val shader: RuntimeShader) {
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { shader = this@SliceShader.shader }
    private val matrices = HashMap<Pair<Boolean, Gamut>, PlaneShaderMatrices>()
    private val none = FloatArray(9)

    private fun of(lch: Boolean, g: Gamut) = matrices.getOrPut(lch to g) { PlaneShaderMatrices(if (lch) Plane.LCH else Plane.OKLCH, g) }

    /**
     * Sets the uniforms for [slice] of [space] at [fixed], [w] by [h] pixels, filled as far as
     * [fill] shows and with [outlines] drawn over it, each at its alpha in [outlineAlpha]. Call
     * just before drawing with [paint]: a drawing keeps the uniforms it was made with.
     */
    fun set(
        slice: Slice, space: Space, fixed: Double, span: Double, fill: Gamut, w: Float, h: Float,
        outlines: List<Gamut>, outlineAlpha: FloatArray,
        surround: Int, fence: Int, fenceWidth: Float,
    ) {
        val s = shader
        val lch = Slices.spaceOf(space) == Space.LCH
        s.setFloatUniform("size", w, h)
        s.setIntUniform("space", if (lch) 1 else 0)
        s.setIntUniform("slice", slice.ordinal)
        s.setFloatUniform("fixedValue", fixed.toFloat())
        val r = Math.toRadians(fixed)
        s.setFloatUniform("hcs", kotlin.math.cos(r).toFloat(), kotlin.math.sin(r).toFloat())
        s.setFloatUniform("lmax", Slices.lightnessMax(space).toFloat())
        s.setFloatUniform("span", span.toFloat())
        val m = of(lch, fill)
        s.setFloatUniform("toTarget", m.toTarget)
        s.setFloatUniform("targetToSrgb", m.targetToSrgb)
        s.setFloatUniform("labToLms", m.labToLms)
        s.setFloatUniform("line0", outlines.getOrNull(0)?.let { of(lch, it).toTarget } ?: none)
        s.setFloatUniform("line1", outlines.getOrNull(1)?.let { of(lch, it).toTarget } ?: none)
        s.setFloatUniform("line2", outlines.getOrNull(2)?.let { of(lch, it).toTarget } ?: none)
        s.setFloatUniform(
            "lineAlpha",
            if (outlines.size > 0) outlineAlpha[0] else 0f,
            if (outlines.size > 1) outlineAlpha[1] else 0f,
            if (outlines.size > 2) outlineAlpha[2] else 0f,
        )
        s.setColorUniform("surround", surround)
        s.setColorUniform("fence", fence)
        s.setFloatUniform("fenceWidth", fenceWidth)
    }

    companion object {
        /** The shader, or null where this phone cannot make it; the CPU picture stands in. */
        fun make(): SliceShader? = runCatching { SliceShader(RuntimeShader(SRC)) }
            .onFailure { android.util.Log.w("SliceShader", "GPU cuts unavailable, drawing on the CPU", it) }
            .getOrNull()

        private const val SRC = """
uniform float2 size;
uniform int space;
uniform int slice;
uniform float fixedValue;
uniform float2 hcs;
uniform float lmax;
uniform float span;
uniform float3x3 toTarget;
uniform float3x3 targetToSrgb;
uniform float3x3 labToLms;
uniform float3x3 line0;
uniform float3x3 line1;
uniform float3x3 line2;
uniform float3 lineAlpha;
layout(color) uniform half4 surround;
layout(color) uniform half4 fence;
uniform float fenceWidth;

const float KAPPA = 24389.0 / 27.0;
const float EPS_LAB = 216.0 / 24389.0;
const float WX = 0.3457 / 0.3585;
const float WZ = (1.0 - 0.3457 - 0.3585) / 0.3585;
// How far past (or inside) a gamut, in linear light, a pixel can be and still be within a few
// pixels of its edge: no channel moves anywhere near this much across one pixel of a cut.
const float NEAR = 0.08;

float labInv(float f) {
    float f3 = f * f * f;
    return f3 > EPS_LAB ? f3 : (116.0 * f - 16.0) / KAPPA;
}

// The pixel's colour in its space's basis: OKLab's cone responses cubed, or D50 XYZ for CIE LCH.
float3 basisAt(float u, float v) {
    float l = fixedValue;
    float c = fixedValue;
    float2 hv = hcs;
    if (slice == 0) {
        l = u * lmax;
        c = (1.0 - v) * span;
    } else {
        float a = radians(u * 360.0);
        hv = float2(cos(a), sin(a));
        if (slice == 1) {
            c = (1.0 - v) * span;
        } else {
            l = (1.0 - v) * lmax;
        }
    }
    if (space == 0) {
        float3 lms = labToLms * float3(l, c * hv.x, c * hv.y);
        return lms * lms * lms;
    }
    float f1 = (l + 16.0) / 116.0;
    float y = l > KAPPA * EPS_LAB ? f1 * f1 * f1 : l / KAPPA;
    return float3(labInv(f1 + c * hv.x / 500.0) * WX, y, labInv(f1 - c * hv.y / 200.0) * WZ);
}

// How far past the gamut a linear colour is: below zero inside, by its nearest margin.
float excess(float3 c) {
    float3 e = max(-c, c - 1.0);
    return max(e.x, max(e.y, e.z));
}

// A gamut's outline at a pixel whose excess is g, and gx and gy one pixel across and down.
float outlineAt(float g, float gx, float gy) {
    float d = g / max(length(float2(gx - g, gy - g)), 1e-12);
    return clamp(fenceWidth * 0.5 + 0.5 - abs(d), 0.0, 1.0);
}

half4 main(float2 p) {
    float du = 1.0 / size.x;
    float dv = 1.0 / size.y;
    float u = p.x * du;
    float v = p.y * dv;
    float3 b = basisAt(u, v);
    float3 t = toTarget * b;
    float g = excess(t);
    float3 lin = targetToSrgb * clamp(t, 0.0, 1.0);
    float g0 = excess(line0 * b);
    float g1 = excess(line1 * b);
    float g2 = excess(line2 * b);
    // Only near an edge does a pixel need to know how far it is: far inside it is whole, far
    // outside it is the surround, and no line passes.
    bool nearEdge = abs(g) < NEAR;
    bool near0 = lineAlpha.x > 0.0 && abs(g0) < NEAR;
    bool near1 = lineAlpha.y > 0.0 && abs(g1) < NEAR;
    bool near2 = lineAlpha.z > 0.0 && abs(g2) < NEAR;
    float cover = g < 0.0 ? 1.0 : 0.0;
    float line = 0.0;
    if (nearEdge || near0 || near1 || near2) {
        // One pixel across and one down: the change over a pixel turns the excess into pixels.
        float3 bx = basisAt(u + du, v);
        float3 by = basisAt(u, v + dv);
        if (nearEdge) {
            float d = g / max(length(float2(excess(toTarget * bx) - g, excess(toTarget * by) - g)), 1e-12);
            cover = clamp(0.5 - d, 0.0, 1.0);
        }
        if (near0) line = max(line, lineAlpha.x * outlineAt(g0, excess(line0 * bx), excess(line0 * by)));
        if (near1) line = max(line, lineAlpha.y * outlineAt(g1, excess(line1 * bx), excess(line1 * by)));
        if (near2) line = max(line, lineAlpha.z * outlineAt(g2, excess(line2 * bx), excess(line2 * by)));
    }
    half4 colour = half4(fromLinearSrgb(half3(lin)), 1.0);
    half4 o = mix(surround, colour, half(cover));
    return mix(o, half4(fence.rgb, 1.0), half(line));
}
"""
    }
}
