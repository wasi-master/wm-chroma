package com.wasimaster.wmchroma.ui.capture

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import com.wasimaster.wmchroma.engine.vision.Kind
import com.wasimaster.wmchroma.engine.vision.Vision

/*
 * The colour-vision preview, laid over the camera's live picture. The simulation is a matrix on
 * linear light: from Android 13 a small shader decodes each pixel to linear, applies it and
 * encodes it again. Before that the same matrix is applied to the encoded values, which is close
 * for greys and a little off for strong colours, and is labelled as a preview anyway.
 */

private const val SHADER = """
uniform shader content;
uniform float3 r0;
uniform float3 r1;
uniform float3 r2;
half4 main(float2 p) {
    half4 c = content.eval(p);
    float3 lin = toLinearSrgb(c.rgb);
    float3 o = clamp(float3(dot(r0, lin), dot(r1, lin), dot(r2, lin)), 0.0, 1.0);
    return half4(fromLinearSrgb(half3(o)), c.a);
}
"""

/** Applies [kind] to [view] (a camera preview in TextureView mode), or clears it for [Kind.NONE]. */
fun applyVision(view: View, kind: Kind) {
    if (kind == Kind.NONE) {
        if (Build.VERSION.SDK_INT >= 31) view.setRenderEffect(null) else view.setLayerType(View.LAYER_TYPE_NONE, null)
        return
    }
    val m = Vision.matrix(kind)
    when {
        Build.VERSION.SDK_INT >= 33 -> view.setRenderEffect(shaderEffect(m))
        Build.VERSION.SDK_INT >= 31 -> view.setRenderEffect(RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(colourMatrix(m))))
        else -> view.setLayerType(View.LAYER_TYPE_HARDWARE, Paint().apply { colorFilter = ColorMatrixColorFilter(colourMatrix(m)) })
    }
}

@RequiresApi(33)
private fun shaderEffect(m: DoubleArray): RenderEffect {
    val s = RuntimeShader(SHADER)
    s.setFloatUniform("r0", m[0].toFloat(), m[1].toFloat(), m[2].toFloat())
    s.setFloatUniform("r1", m[3].toFloat(), m[4].toFloat(), m[5].toFloat())
    s.setFloatUniform("r2", m[6].toFloat(), m[7].toFloat(), m[8].toFloat())
    return RenderEffect.createRuntimeShaderEffect(s, "content")
}

private fun colourMatrix(m: DoubleArray) = ColorMatrix(
    floatArrayOf(
        m[0].toFloat(), m[1].toFloat(), m[2].toFloat(), 0f, 0f,
        m[3].toFloat(), m[4].toFloat(), m[5].toFloat(), 0f, 0f,
        m[6].toFloat(), m[7].toFloat(), m[8].toFloat(), 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    ),
)
