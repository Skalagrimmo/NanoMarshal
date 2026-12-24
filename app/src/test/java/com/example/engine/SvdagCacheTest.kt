package com.example.engine

import com.example.data.model.CoverHeight
import com.example.data.model.VoxelType
import org.junit.Assert.*
import org.junit.Test

class SvdagCacheTest {
    @Test
    fun unchangedTerrainAndCosmeticDamageReuseDag() {
        val terrain = VoxelTerrain(8, 8)
        val engine = SvdagEngine(8, 8)
        assertTrue(engine.rebuildDagIfChanged(terrain))
        val nodes = engine.uniqueDagNodesCount
        assertFalse(engine.rebuildDagIfChanged(terrain))
        terrain.tiles[2][3].health -= 10f
        terrain.tiles[2][3].hitFlashTimer = 1f
        terrain.tiles[2][3].lodLevel = 2
        assertFalse(engine.rebuildDagIfChanged(terrain))
        assertEquals(nodes, engine.uniqueDagNodesCount)
    }

    @Test
    fun directMutationsInvalidateEveryStructuralKeyField() {
        val terrain = VoxelTerrain(8, 8)
        val engine = SvdagEngine(8, 8)
        engine.rebuildDag(terrain)
        val tile = terrain.tiles[4][5]
        tile.type = VoxelType.HIGH_COVER_WALL
        assertTrue(engine.rebuildDagIfChanged(terrain))
        tile.elevationZ = 2
        assertTrue(engine.rebuildDagIfChanged(terrain))
        tile.coverHeight = CoverHeight.HIGH
        assertTrue(engine.rebuildDagIfChanged(terrain))
        tile.isDisintegrated = true
        assertTrue(engine.rebuildDagIfChanged(terrain))
        assertFalse(engine.rebuildDagIfChanged(terrain))
    }

    @Test
    fun replacementTilesAndNewMissionRefreshReferences() {
        val terrain = VoxelTerrain(8, 8)
        val engine = SvdagEngine(8, 8)
        engine.rebuildDag(terrain)
        terrain.tiles[1][1] = terrain.tiles[1][1].copy()
        assertTrue(engine.rebuildDagIfChanged(terrain))
        assertFalse(engine.rebuildDagIfChanged(terrain))
        val newTerrain = VoxelTerrain(8, 8)
        assertTrue(engine.rebuildDagIfChanged(newTerrain))
        assertFalse(engine.rebuildDagIfChanged(newTerrain))
    }
}
