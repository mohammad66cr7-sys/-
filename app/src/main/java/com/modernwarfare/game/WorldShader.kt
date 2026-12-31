package com.modernwarfare.game

import android.opengl.GLES20

/** GLES 2.0 directional-light shader with distance fog for a readable large scene. */
internal class WorldShader {
    private val program: Int
    val position: Int
    val normal: Int
    private val mvpLocation: Int
    private val modelLocation: Int
    private val viewLocation: Int
    private val colorLocation: Int
    private val lightLocation: Int
    private val fogColorLocation: Int
    private val fogRangeLocation: Int

    init {
        val vertex = """
            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mat4 uView;
            attribute vec3 aPosition;
            attribute vec3 aNormal;
            varying vec3 vNormal;
            varying float vDistance;
            void main() {
                vec4 world = uModel * vec4(aPosition, 1.0);
                vec4 viewPosition = uView * world;
                vNormal = normalize(mat3(uModel) * aNormal);
                vDistance = length(viewPosition.xyz);
                gl_Position = uMvp * vec4(aPosition, 1.0);
            }
        """.trimIndent()
        val fragment = """
            precision mediump float;
            uniform vec4 uColor;
            uniform vec3 uLightDirection;
            uniform vec3 uFogColor;
            uniform vec2 uFogRange;
            varying vec3 vNormal;
            varying float vDistance;
            void main() {
                float diffuse = max(dot(normalize(vNormal), normalize(-uLightDirection)), 0.0);
                float lighting = 0.34 + diffuse * 0.66;
                vec3 litColor = uColor.rgb * lighting;
                float fog = smoothstep(uFogRange.x, uFogRange.y, vDistance);
                gl_FragColor = vec4(mix(litColor, uFogColor, fog), uColor.a);
            }
        """.trimIndent()
        program = link(vertex, fragment)
        position = GLES20.glGetAttribLocation(program, "aPosition")
        normal = GLES20.glGetAttribLocation(program, "aNormal")
        mvpLocation = GLES20.glGetUniformLocation(program, "uMvp")
        modelLocation = GLES20.glGetUniformLocation(program, "uModel")
        viewLocation = GLES20.glGetUniformLocation(program, "uView")
        colorLocation = GLES20.glGetUniformLocation(program, "uColor")
        lightLocation = GLES20.glGetUniformLocation(program, "uLightDirection")
        fogColorLocation = GLES20.glGetUniformLocation(program, "uFogColor")
        fogRangeLocation = GLES20.glGetUniformLocation(program, "uFogRange")
    }

    fun use(mvp: FloatArray, model: FloatArray, view: FloatArray, color: FloatArray, fog: FloatArray) {
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(mvpLocation, 1, false, mvp, 0)
        GLES20.glUniformMatrix4fv(modelLocation, 1, false, model, 0)
        GLES20.glUniformMatrix4fv(viewLocation, 1, false, view, 0)
        GLES20.glUniform4fv(colorLocation, 1, color, 0)
        GLES20.glUniform3f(lightLocation, -0.45f, -1f, -0.3f)
        GLES20.glUniform3f(fogColorLocation, fog[0], fog[1], fog[2])
        GLES20.glUniform2f(fogRangeLocation, fog[3], fog[4])
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        check(shader != 0) { "Unable to create GLES shader" }
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val message = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            error("GLES shader compilation failed: $message")
        }
        return shader
    }

    private fun link(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compile(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val linkedProgram = GLES20.glCreateProgram()
        GLES20.glAttachShader(linkedProgram, vertexShader)
        GLES20.glAttachShader(linkedProgram, fragmentShader)
        GLES20.glBindAttribLocation(linkedProgram, 0, "aPosition")
        GLES20.glBindAttribLocation(linkedProgram, 1, "aNormal")
        GLES20.glLinkProgram(linkedProgram)
        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)
        val status = IntArray(1)
        GLES20.glGetProgramiv(linkedProgram, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val message = GLES20.glGetProgramInfoLog(linkedProgram)
            GLES20.glDeleteProgram(linkedProgram)
            error("GLES program link failed: $message")
        }
        return linkedProgram
    }
}
