package com.modernwarfare.game

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Stage 18: bounded GLB 2.0 container reader for static PBR mesh data.
 *
 * This deliberately does not pretend to support skinned animation or texture decoding.
 * It extracts validated CPU-side geometry/material metadata for a later GLES upload stage.
 */
internal object GltfAssetPipeline {
    private const val GLB_MAGIC = 0x46546C67
    private const val JSON_CHUNK = 0x4E4F534A
    private const val BIN_CHUNK = 0x004E4942
    private const val MAX_FILE_BYTES = 64 * 1024 * 1024

    data class Material(
        val baseColor: FloatArray,
        val metallic: Float,
        val roughness: Float
    )

    data class Primitive(
        val positions: FloatArray,
        val normals: FloatArray,
        val texCoords: FloatArray,
        val indices: IntArray,
        val material: Material
    )

    data class Model(val primitives: List<Primitive>, val sourceBytes: Int)

    fun load(context: Context, assetPath: String): Model {
        require(assetPath.startsWith("models/") && !assetPath.contains("..")) {
            "GLB asset must be inside assets/models"
        }
        val bytes = context.assets.open(assetPath).use { it.readBytes() }
        return parse(bytes)
    }

    fun parse(bytes: ByteArray): Model {
        require(bytes.size in 20..MAX_FILE_BYTES) { "GLB size is outside supported limits" }
        val glb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        require(glb.int == GLB_MAGIC) { "Invalid GLB magic" }
        require(glb.int == 2) { "Only glTF binary version 2 is supported" }
        require(glb.int == bytes.size) { "GLB declared length does not match file size" }

        var json: JSONObject? = null
        var binary: ByteBuffer? = null
        while (glb.remaining() >= 8) {
            val length = glb.int
            val type = glb.int
            require(length >= 0 && length <= glb.remaining()) { "Invalid GLB chunk length" }
            val chunk = ByteArray(length)
            glb.get(chunk)
            when (type) {
                JSON_CHUNK -> {
                    require(json == null) { "GLB contains multiple JSON chunks" }
                    json = JSONObject(chunk.toString(Charsets.UTF_8).trimEnd('\u0000', ' ', '\n', '\r', '\t'))
                }
                BIN_CHUNK -> {
                    require(binary == null) { "GLB contains multiple BIN chunks" }
                    binary = ByteBuffer.wrap(chunk).order(ByteOrder.LITTLE_ENDIAN)
                }
            }
        }
        require(glb.remaining() == 0) { "GLB has an incomplete trailing chunk header" }
        val root = requireNotNull(json) { "GLB JSON chunk is missing" }
        val asset = root.optJSONObject("asset") ?: error("glTF asset metadata is missing")
        require(asset.optString("version") == "2.0") { "Only glTF 2.0 is supported" }
        val buffers = root.optJSONArray("buffers") ?: error("glTF buffers are missing")
        require(buffers.length() == 1 && !buffers.getJSONObject(0).has("uri")) {
            "Only one embedded GLB binary buffer is supported"
        }
        val bin = requireNotNull(binary) { "GLB binary chunk is missing" }
        require(buffers.getJSONObject(0).optInt("byteLength", -1) in 0..bin.limit()) {
            "Declared binary buffer length is invalid"
        }

        val views = root.optJSONArray("bufferViews") ?: JSONArray()
        val accessors = root.optJSONArray("accessors") ?: JSONArray()
        val materials = root.optJSONArray("materials") ?: JSONArray()
        val meshes = root.optJSONArray("meshes") ?: error("glTF meshes are missing")
        val output = mutableListOf<Primitive>()

        for (meshIndex in 0 until meshes.length()) {
            val primitives = meshes.getJSONObject(meshIndex).optJSONArray("primitives")
                ?: error("Mesh $meshIndex has no primitives")
            for (primitiveIndex in 0 until primitives.length()) {
                val primitive = primitives.getJSONObject(primitiveIndex)
                require(primitive.optInt("mode", 4) == 4) { "Only triangle primitives are supported" }
                require(!primitive.has("targets")) { "Morph targets are not supported by this loader" }
                val attributes = primitive.optJSONObject("attributes") ?: error("Primitive attributes missing")
                require(!attributes.has("JOINTS_0") && !attributes.has("WEIGHTS_0")) {
                    "Skinned primitives are not supported by the static mesh loader"
                }
                val positionAccessor = attributes.optInt("POSITION", -1)
                require(positionAccessor >= 0) { "Primitive POSITION attribute is required" }
                val positions = readFloatAttribute(positionAccessor, 3, accessors, views, bin)
                val vertexCount = positions.size / 3
                require(vertexCount in 1..1_000_000) { "Primitive vertex count is invalid" }
                val normals = if (attributes.has("NORMAL")) {
                    readFloatAttribute(attributes.getInt("NORMAL"), 3, accessors, views, bin).also {
                        require(it.size == vertexCount * 3) { "NORMAL count does not match POSITION" }
                    }
                } else FloatArray(vertexCount * 3)
                val texCoords = if (attributes.has("TEXCOORD_0")) {
                    readFloatAttribute(attributes.getInt("TEXCOORD_0"), 2, accessors, views, bin).also {
                        require(it.size == vertexCount * 2) { "TEXCOORD_0 count does not match POSITION" }
                    }
                } else FloatArray(vertexCount * 2)
                val indices = if (primitive.has("indices")) {
                    readIndices(primitive.getInt("indices"), accessors, views, bin)
                } else IntArray(vertexCount) { it }
                require(indices.isNotEmpty() && indices.size % 3 == 0 && indices.all { it in 0 until vertexCount }) {
                    "Primitive indices are invalid"
                }
                val materialIndex = primitive.optInt("material", -1)
                val material = if (materialIndex in 0 until materials.length()) {
                    readMaterial(materials.getJSONObject(materialIndex))
                } else Material(floatArrayOf(1f, 1f, 1f, 1f), 1f, 1f)
                output += Primitive(positions, normals, texCoords, indices, material)
            }
        }
        require(output.isNotEmpty()) { "GLB contains no renderable triangle primitives" }
        return Model(output, bytes.size)
    }

    private fun accessorRange(
        accessorIndex: Int, accessors: JSONArray, views: JSONArray, binary: ByteBuffer,
        expectedType: String, allowedComponents: Set<Int>
    ): Triple<JSONObject, Int, Int> {
        require(accessorIndex in 0 until accessors.length()) { "Accessor index is out of range" }
        val accessor = accessors.getJSONObject(accessorIndex)
        require(accessor.optString("type") == expectedType) { "Unexpected accessor type" }
        require(!accessor.has("sparse")) { "Sparse accessors are not supported" }
        val componentType = accessor.optInt("componentType", -1)
        require(componentType in allowedComponents) { "Unsupported accessor component type" }
        val viewIndex = accessor.optInt("bufferView", -1)
        require(viewIndex in 0 until views.length()) { "Accessor bufferView is invalid" }
        val view = views.getJSONObject(viewIndex)
        require(view.optInt("buffer", 0) == 0) { "Only buffer zero is supported" }
        val count = accessor.optInt("count", -1)
        require(count > 0 && count <= 1_000_000) { "Accessor count is invalid" }
        val componentBytes = when (componentType) {
            5121 -> 1
            5123 -> 2
            5125, 5126 -> 4
            else -> error("Unsupported component size")
        }
        val components = when (expectedType) {
            "SCALAR" -> 1
            "VEC2" -> 2
            "VEC3" -> 3
            else -> error("Unsupported accessor shape")
        }
        val elementBytes = componentBytes * components
        val stride = view.optInt("byteStride", elementBytes)
        require(stride >= elementBytes && stride <= 252) { "Accessor stride is invalid" }
        val viewStart = view.optInt("byteOffset", 0)
        val viewLength = view.optInt("byteLength", -1)
        val accessorOffset = accessor.optInt("byteOffset", 0)
        val start = viewStart + accessorOffset
        val end = start.toLong() + (count - 1L) * stride + elementBytes
        require(viewStart >= 0 && viewLength >= 0 && accessorOffset >= 0 &&
            end <= viewStart.toLong() + viewLength && end <= binary.limit()) {
            "Accessor reads outside its bufferView"
        }
        return Triple(accessor, start, stride)
    }

    private fun readFloatAttribute(
        index: Int, components: Int, accessors: JSONArray, views: JSONArray, binary: ByteBuffer
    ): FloatArray {
        val type = when (components) { 2 -> "VEC2"; 3 -> "VEC3"; else -> error("Unsupported attribute") }
        val (accessor, start, stride) = accessorRange(index, accessors, views, binary, type, setOf(5126))
        val count = accessor.getInt("count")
        val result = FloatArray(count * components)
        val source = binary.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        var out = 0
        for (vertex in 0 until count) {
            source.position(start + vertex * stride)
            repeat(components) { result[out++] = source.float.also { require(it.isFinite()) { "Non-finite vertex data" } } }
        }
        return result
    }

    private fun readIndices(index: Int, accessors: JSONArray, views: JSONArray, binary: ByteBuffer): IntArray {
        val (accessor, start, stride) = accessorRange(index, accessors, views, binary, "SCALAR", setOf(5121, 5123, 5125))
        val count = accessor.getInt("count")
        val componentType = accessor.getInt("componentType")
        val source = binary.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        return IntArray(count) { i ->
            source.position(start + i * stride)
            when (componentType) {
                5121 -> source.get().toInt() and 0xff
                5123 -> source.short.toInt() and 0xffff
                else -> source.int.also { require(it >= 0) { "Index exceeds signed integer range" } }
            }
        }
    }

    private fun readMaterial(value: JSONObject): Material {
        val pbr = value.optJSONObject("pbrMetallicRoughness") ?: JSONObject()
        val colorJson = pbr.optJSONArray("baseColorFactor") ?: JSONArray().put(1f).put(1f).put(1f).put(1f)
        require(colorJson.length() == 4) { "baseColorFactor must have four components" }
        val color = FloatArray(4) { i -> colorJson.getDouble(i).toFloat().also { require(it.isFinite() && it in 0f..1f) } }
        val metallic = pbr.optDouble("metallicFactor", 1.0).toFloat().coerceIn(0f, 1f)
        val roughness = pbr.optDouble("roughnessFactor", 1.0).toFloat().coerceIn(0f, 1f)
        return Material(color, metallic, roughness)
    }
}
