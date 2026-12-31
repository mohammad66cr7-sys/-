package com.modernwarfare.game

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Reusable indexed-free unit cube with per-face normals; instances are transformed by the renderer. */
internal class CubeMesh {
    private val vertexBuffer: FloatBuffer
    private val vertexCount: Int

    init {
        val data = floatArrayOf(
            // Front (-Z)
            -0.5f,-0.5f,-0.5f, 0f,0f,-1f,  0.5f,0.5f,-0.5f, 0f,0f,-1f,  0.5f,-0.5f,-0.5f, 0f,0f,-1f,
            -0.5f,-0.5f,-0.5f, 0f,0f,-1f, -0.5f,0.5f,-0.5f, 0f,0f,-1f,  0.5f,0.5f,-0.5f, 0f,0f,-1f,
            // Back (+Z)
            -0.5f,-0.5f,0.5f, 0f,0f,1f,  0.5f,-0.5f,0.5f, 0f,0f,1f,  0.5f,0.5f,0.5f, 0f,0f,1f,
            -0.5f,-0.5f,0.5f, 0f,0f,1f,  0.5f,0.5f,0.5f, 0f,0f,1f, -0.5f,0.5f,0.5f, 0f,0f,1f,
            // Left (-X)
            -0.5f,-0.5f,-0.5f, -1f,0f,0f, -0.5f,-0.5f,0.5f, -1f,0f,0f, -0.5f,0.5f,0.5f, -1f,0f,0f,
            -0.5f,-0.5f,-0.5f, -1f,0f,0f, -0.5f,0.5f,0.5f, -1f,0f,0f, -0.5f,0.5f,-0.5f, -1f,0f,0f,
            // Right (+X)
            0.5f,-0.5f,-0.5f, 1f,0f,0f, 0.5f,0.5f,0.5f, 1f,0f,0f, 0.5f,-0.5f,0.5f, 1f,0f,0f,
            0.5f,-0.5f,-0.5f, 1f,0f,0f, 0.5f,0.5f,-0.5f, 1f,0f,0f, 0.5f,0.5f,0.5f, 1f,0f,0f,
            // Top (+Y)
            -0.5f,0.5f,-0.5f, 0f,1f,0f, -0.5f,0.5f,0.5f, 0f,1f,0f, 0.5f,0.5f,0.5f, 0f,1f,0f,
            -0.5f,0.5f,-0.5f, 0f,1f,0f, 0.5f,0.5f,0.5f, 0f,1f,0f, 0.5f,0.5f,-0.5f, 0f,1f,0f,
            // Bottom (-Y)
            -0.5f,-0.5f,-0.5f, 0f,-1f,0f, 0.5f,-0.5f,0.5f, 0f,-1f,0f, -0.5f,-0.5f,0.5f, 0f,-1f,0f,
            -0.5f,-0.5f,-0.5f, 0f,-1f,0f, 0.5f,-0.5f,-0.5f, 0f,-1f,0f, 0.5f,-0.5f,0.5f, 0f,-1f,0f
        )
        vertexCount = data.size / 6
        vertexBuffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        vertexBuffer.put(data).position(0)
    }

    fun draw(positionAttribute: Int, normalAttribute: Int) {
        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(positionAttribute)
        GLES20.glVertexAttribPointer(positionAttribute, 3, GLES20.GL_FLOAT, false, 24, vertexBuffer)
        vertexBuffer.position(3)
        GLES20.glEnableVertexAttribArray(normalAttribute)
        GLES20.glVertexAttribPointer(normalAttribute, 3, GLES20.GL_FLOAT, false, 24, vertexBuffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        GLES20.glDisableVertexAttribArray(positionAttribute)
        GLES20.glDisableVertexAttribArray(normalAttribute)
    }
}
