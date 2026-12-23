package com.absinthe.libchecker.view.app

import android.graphics.Canvas
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.core.graphics.withScale
import kotlin.math.ceil

/** Refract the pager, not the tabs or the animated thumb. Record only the moving pill plus
 * a guard band for the blur kernel; IME movement does not change the shader uniforms. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class NavigationGlass {
  private val node = RenderNode("LC.NavigationGlass")
  private val shader = RuntimeShader(
    """
    uniform shader scene;
    uniform float2 halfSize;
    uniform float pad;
    half4 main(float2 xy) {
      float2 p = xy - halfSize - float2(pad);
      float span = max(halfSize.x - halfSize.y, 0.0);
      float2 normal = p - float2(clamp(p.x, -span, span), 0.0);
      float r = length(normal) / max(halfSize.y, 1.0);
      float edge = smoothstep(0.48, 1.0, r);
      float2 sampleAt = xy - normal * (0.04 + edge * 0.23);
      half4 color = scene.eval(sampleAt);
      float rim = smoothstep(0.88, 1.0, r) * (0.24 - 0.14 * normal.y / halfSize.y);
      return mix(color, half4(1.0), half(rim));
    }
    """.trimIndent()
  )
  private val blur = RenderEffect.createBlurEffect(4f, 4f, Shader.TileMode.CLAMP)

  fun draw(canvas: Canvas, source: RenderNode, sourceOffset: Float, left: Float, top: Float, width: Float, height: Float) {
    val scale = NAV_BACKDROP_DOWNSAMPLE.toFloat()
    val w = ceil(width / scale).toInt().coerceAtLeast(1)
    val h = ceil(height / scale).toInt().coerceAtLeast(1)
    val pad = 16
    if (node.setPosition(0, 0, w + 2 * pad, h + 2 * pad)) {
      shader.setFloatUniform("halfSize", w / 2f, h / 2f)
      shader.setFloatUniform("pad", pad.toFloat())
      node.setRenderEffect(RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(shader, "scene"), blur))
    }
    val x = left / scale - pad
    val y = top / scale - pad
    val recording = node.beginRecording()
    recording.translate(-x, -y - sourceOffset)
    recording.drawRenderNode(source)
    node.endRecording()
    canvas.withScale(scale, scale) {
      translate(x, y)
      drawRenderNode(node)
    }
  }
}
