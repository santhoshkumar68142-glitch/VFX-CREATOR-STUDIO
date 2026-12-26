package com.vfxcreator.studio.threeD

import kotlin.math.max
import kotlin.math.min

data class ObjMeshData(
    val vertices: FloatArray,
    val indices: ShortArray
) {
    val vertexCount: Int get() = vertices.size / 6
    val triangleCount: Int get() = indices.size / 3
}

/**
 * Loads the geometry subset of Wavefront OBJ: vertex positions and polygon faces.
 * Texture coordinates, normals, materials and groups are safely ignored.
 */
object ObjMeshLoader {
    fun parse(source: String): ObjMeshData {
        val positions = mutableListOf<Vector3>()
        val triangles = mutableListOf<IntArray>()

        source.lineSequence().forEach { rawLine ->
            val line = rawLine.substringBefore('#').trim()
            if (line.isEmpty()) return@forEach
            val parts = line.split(Regex("\\s+"))
            when (parts.firstOrNull()) {
                "v" -> {
                    if (parts.size >= 4) {
                        val x = parts[1].toFloatOrNull() ?: return@forEach
                        val y = parts[2].toFloatOrNull() ?: return@forEach
                        val z = parts[3].toFloatOrNull() ?: return@forEach
                        positions += Vector3(x, y, z)
                    }
                }
                "f" -> {
                    if (parts.size >= 4) {
                        val face = parts.drop(1).mapNotNull { token ->
                            val rawIndex = token.substringBefore('/').toIntOrNull() ?: return@mapNotNull null
                            val index = if (rawIndex > 0) rawIndex - 1 else positions.size + rawIndex
                            index.takeIf { it in positions.indices }
                        }
                        if (face.size >= 3) {
                            for (i in 1 until face.lastIndex) {
                                triangles += intArrayOf(face[0], face[i], face[i + 1])
                            }
                        }
                    }
                }
            }
        }

        require(positions.size >= 3) { "OBJ file must contain at least three vertices." }
        require(triangles.isNotEmpty()) { "OBJ file has no valid polygon faces." }
        require(positions.size <= Short.MAX_VALUE.toInt()) { "OBJ model is too large for the mobile preview." }

        val minX = positions.minOf { it.x }
        val minY = positions.minOf { it.y }
        val minZ = positions.minOf { it.z }
        val maxX = positions.maxOf { it.x }
        val maxY = positions.maxOf { it.y }
        val maxZ = positions.maxOf { it.z }
        val centerX = (minX + maxX) / 2f
        val centerY = (minY + maxY) / 2f
        val centerZ = (minZ + maxZ) / 2f
        val extent = max(max(maxX - minX, maxY - minY), maxZ - minZ).coerceAtLeast(0.0001f)
        val vertices = FloatArray(positions.size * 6)
        positions.forEachIndexed { index, point ->
            val offset = index * 6
            val normalizedY = ((point.y - minY) / extent).coerceIn(0f, 1f)
            vertices[offset] = (point.x - centerX) * 2f / extent
            vertices[offset + 1] = (point.y - centerY) * 2f / extent
            vertices[offset + 2] = (point.z - centerZ) * 2f / extent
            vertices[offset + 3] = 0.25f + normalizedY * 0.65f
            vertices[offset + 4] = 0.45f
            vertices[offset + 5] = 1f - normalizedY * 0.45f
        }
        val indices = ShortArray(triangles.size * 3)
        triangles.forEachIndexed { triangleIndex, triangle ->
            for (corner in 0..2) indices[triangleIndex * 3 + corner] = triangle[corner].toShort()
        }
        return ObjMeshData(vertices, indices)
    }
}
