package com.vfxcreator.studio.threeD

import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue

class ObjMeshLoaderTest {
    @Test
    fun parsesTriangleAndNormalizesVertices() {
        val mesh = ObjMeshLoader.parse(
            """
            v -1 -1 0
            v 1 -1 0
            v 0 1 0
            f 1 2 3
            """.trimIndent()
        )
        assertEquals(3, mesh.vertexCount)
        assertEquals(1, mesh.triangleCount)
        assertEquals(18, mesh.vertices.size)
        assertTrue(mesh.vertices.all { it.isFinite() })
        assertTrue(mesh.vertices.take(18).filterIndexed { index, _ -> index % 6 < 3 }.all { it in -1f..1f })
    }

    @Test
    fun triangulatesPolygonAndSupportsNegativeIndices() {
        val mesh = ObjMeshLoader.parse(
            """
            v -1 -1 0
            v 1 -1 0
            v 1 1 0
            v -1 1 0
            f -4 -3 -2 -1
            """.trimIndent()
        )
        assertEquals(4, mesh.vertexCount)
        assertEquals(2, mesh.triangleCount)
        assertEquals(6, mesh.indices.size)
    }

    @Test
    fun ignoresTextureAndNormalIndexSuffixes() {
        val mesh = ObjMeshLoader.parse(
            """
            v 0 0 0
            v 1 0 0
            v 0 1 0
            vt 0 0
            vn 0 0 1
            f 1/1/1 2/1/1 3/1/1
            """.trimIndent()
        )
        assertEquals(1, mesh.triangleCount)
    }

    @Test
    fun rejectsFileWithoutFaces() {
        assertThrows(IllegalArgumentException::class.java) {
            ObjMeshLoader.parse("v 0 0 0\nv 1 0 0\nv 0 1 0")
        }
    }
}
