package com.example.engine

import com.example.data.model.DefaultMissions
import com.example.data.model.DefaultWeapons
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class MissionRetryTest {
    @Test
    fun repeatedDefeatAndRetryClearsPreviousRun() {
        val engine = GameEngine(DefaultMissions.MISSION_1)
        try {
            val originalType = engine.terrain.tiles[2][2].type
            val originalHealth = engine.terrain.tiles[2][2].health
            repeat(3) {
                val player = engine.gameState.value.player
                engine.fogOfWar.triggerRadarPing(player.x, player.y)
                engine.spawnMuzzleFlashLight(player.x, player.y)
                engine.weaponSystem.fireWeapon(
                    weapon = DefaultWeapons.PLASMA_RIFLE,
                    originX = player.x, originY = player.y,
                    targetX = player.x + 400f, targetY = player.y,
                    isPlayerOwned = true
                )
                assertTrue(engine.weaponSystem.getActiveProjectiles().isNotEmpty())
                assertEquals(1, engine.transientLightCount)
                engine.terrain.tiles[2][2].health = 1f
                player.health = 0f
                player.nanoShield = 0f
                engine.update(16L)
                assertTrue(engine.gameState.value.isGameOver)

                engine.prepareRetry()
                assertTrue(engine.gameState.value.isGameOver)
                assertTrue(engine.gameState.value.particles.isEmpty())
                assertTrue(engine.gameState.value.enemies.isEmpty())
                engine.initMission()
                val reset = engine.gameState.value
                assertFalse(reset.isGameOver)
                assertFalse(reset.isVictory)
                assertFalse(reset.player.isFiring)
                assertEquals(100f, reset.player.health, 0.001f)
                assertEquals(0L, reset.missionTimeMs)
                assertTrue(reset.particles.isEmpty())
                assertTrue(reset.bullets.isEmpty())
                assertTrue(reset.throwables.isEmpty())
                assertTrue(engine.weaponSystem.getActiveProjectiles().isEmpty())
                assertEquals(0, engine.transientLightCount)
                assertTrue(engine.fogOfWar.activeRadarPings.isEmpty())
                assertEquals(0, engine.fogOfWar.exploredTileCount)
                assertEquals(45, engine.fogOfWar.mistParticles.size)
                assertEquals(originalType, engine.terrain.tiles[2][2].type)
                assertEquals(originalHealth, engine.terrain.tiles[2][2].health, 0.001f)
            }
        } finally {
            engine.close()
        }
    }

    @Test
    fun liveShotUsesOnlyTheActiveBulletPath() {
        val engine = GameEngine(DefaultMissions.MISSION_1)
        try {
            val ammo = engine.gameState.value.player.currentAmmo
            engine.triggerPlayerShot()
            assertEquals(ammo - 1, engine.gameState.value.player.currentAmmo)
            assertEquals(1, engine.gameState.value.bullets.size)
            assertTrue(engine.weaponSystem.getActiveProjectiles().isEmpty())
        } finally {
            engine.close()
        }
    }

    @Test
    fun defeatedPlayerCannotFireOrMove() {
        val engine = GameEngine(DefaultMissions.MISSION_1)
        try {
            engine.gameState.value.player.health = 0f
            engine.update(16L)
            assertTrue(engine.gameState.value.isGameOver)
            val before = engine.gameState.value
            engine.handlePlayerMoveInput(1f, 0f)
            engine.handlePlayerAimInput(0f, true)
            engine.triggerPlayerShot()
            assertEquals(before, engine.gameState.value)
        } finally {
            engine.close()
        }
    }
}
