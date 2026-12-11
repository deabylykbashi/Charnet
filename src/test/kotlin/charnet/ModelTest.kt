package charnet

import java.io.File
import java.nio.file.Files
import java.time.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Every AppState gets its own temp save file, so tests never touch ~/.charnet. */
private fun tempFile(): File = File(Files.createTempDirectory("charnet-test").toFile(), "save.properties")

private fun newState(file: File = tempFile()) = AppState(file)

private fun item(id: String): ShopItem = itemById(id)!!

class TaskTest {
    @Test fun taskWithNoPartsCountsAsOneSession() {
        val t = Task("a", needed = 0)
        assertEquals(1, t.sessions)
        assertFalse(t.complete)
        assertEquals(1, t.remaining)
    }

    @Test fun taskIsCompleteWhenDoneReachesSessions() {
        assertTrue(Task("a", needed = 3, done = 3).complete)
        assertFalse(Task("a", needed = 3, done = 2).complete)
    }

    @Test fun remainingNeverGoesNegative() {
        assertEquals(0, Task("a", needed = 2, done = 5).remaining)
    }
}

class ItemHelpersTest {
    @Test fun baseItemIdCutsAtHash() {
        assertEquals("plant", baseItemId("plant#2"))
        assertEquals("plant", baseItemId("plant"))
    }

    @Test fun itemByIdFindsItemsAndCopies() {
        assertEquals("plant", itemById("plant")?.id)
        assertEquals("plant", itemById("plant#3")?.id)
        assertEquals(GIFT.id, itemById(GIFT.id)?.id)
        assertNull(itemById("does-not-exist"))
    }

    @Test fun kindHelpersMatchKind() {
        assertTrue(item("plant").isDecor)
        assertTrue(item("scarf").isWear)
        assertTrue(item("bg_cozy").isBackground)
    }

    @Test fun shopIdsAreUnique() {
        val ids = SHOP.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test fun shopItemsAreSane() {
        SHOP.forEach {
            assertTrue(it.price >= 0, "${it.id} has a negative price")
            assertTrue(it.file.isNotBlank(), "${it.id} has no file")
            assertTrue(it.fs > 0f && it.fs <= 1f, "${it.id} has a bad size")
            assertTrue(it.fx in 0f..1f && it.fy in 0f..1f, "${it.id} starts outside the room")
        }
    }

    @Test fun focusAndBreakLengths() {
        val s = newState()
        assertEquals(25 * 60, focusSeconds(s))
        s.fastTimers = true
        assertEquals(2, focusSeconds(s))
        assertEquals(5 * 60, breakSeconds(s))
    }
}

class TasksTest {
    @Test fun addTaskTrimsTitleAndStartsEmpty() {
        val s = newState()
        s.addTask("  Study  ", 0)
        assertEquals("Study", s.tasks[0].title)
        assertEquals(0, s.tasks[0].done)
    }

    @Test fun addTaskNeverAllowsNegativeSessions() {
        val s = newState()
        s.addTask("x", -4)
        assertEquals(0, s.tasks[0].needed)
    }

    @Test fun removeTask() {
        val s = newState()
        s.addTask("a", 0); s.addTask("b", 0)
        s.removeTask(0)
        assertEquals(listOf("b"), s.tasks.map { it.title })
    }

    @Test fun firstBulletTakesTaskFromOneToTwoSessions() {
        val s = newState()
        s.addTask("a", 0)
        s.addBullet(0, "part 1")
        assertEquals(2, s.tasks[0].sessions)
        s.addBullet(0, "part 2")
        assertEquals(3, s.tasks[0].sessions)
        assertEquals(2, s.tasks[0].bullets.size)
    }

    @Test fun blankBulletIsIgnored() {
        val s = newState()
        s.addTask("a", 0)
        s.addBullet(0, "   ")
        assertTrue(s.tasks[0].bullets.isEmpty())
        assertEquals(1, s.tasks[0].sessions)
    }

    @Test fun addBulletToMissingTaskDoesNothing() {
        val s = newState()
        s.addBullet(5, "x")
        assertTrue(s.tasks.isEmpty())
    }

    @Test fun toggleBulletFlipsDone() {
        val s = newState()
        s.addTask("a", 0); s.addBullet(0, "p")
        s.toggleBullet(0, 0)
        assertTrue(s.tasks[0].bullets[0].done)
        s.toggleBullet(0, 0)
        assertFalse(s.tasks[0].bullets[0].done)
    }

    @Test fun removeBulletRemovesOneSession() {
        val s = newState()
        s.addTask("a", 0); s.addBullet(0, "p1"); s.addBullet(0, "p2")
        s.removeBullet(0, 0)
        assertEquals(listOf("p2"), s.tasks[0].bullets.map { it.text })
        assertEquals(2, s.tasks[0].sessions)
    }

    @Test fun tasksCompletedCountsOnlyFinished() {
        val s = newState()
        s.addTask("a", 0); s.addTask("b", 0)
        s.finishFocus(listOf(0))
        assertEquals(1, s.tasksCompleted)
    }
}

class FocusAndPointsTest {
    @Test fun finishFocusAwardsPointsSessionsAndActiveDay() {
        val s = newState()
        s.addTask("a", 0)
        val earned = s.finishFocus(listOf(0))
        assertEquals(POMODORO_POINTS, earned)
        assertEquals(POMODORO_POINTS, s.points)
        assertEquals(1, s.pomodoros)
        assertEquals(1, s.tasks[0].done)
        assertEquals(1, s.totalTasksCompleted)
        assertTrue(LocalDate.now() in s.activeDays)
    }

    @Test fun duplicateIndicesCountOnce() {
        val s = newState()
        s.addTask("a", 0); s.addBullet(0, "p")
        s.finishFocus(listOf(0, 0, 0))
        assertEquals(1, s.tasks[0].done)
    }

    @Test fun outOfRangeIndicesAreIgnored() {
        val s = newState()
        s.finishFocus(listOf(7))
        assertEquals(1, s.pomodoros)
    }

    @Test fun completingAlreadyCompleteTaskDoesNotRecountIt() {
        val s = newState()
        s.addTask("a", 0)
        s.finishFocus(listOf(0))
        s.finishFocus(listOf(0))
        assertEquals(1, s.totalTasksCompleted)
    }

    @Test fun activeDayIsNotDuplicated() {
        val s = newState()
        s.finishFocus(emptyList()); s.finishFocus(emptyList())
        assertEquals(1, s.activeDays.size)
    }

    @Test fun addPoints() {
        val s = newState()
        s.addPoints(15)
        assertEquals(15, s.points)
    }

    @Test fun recordGameCountsPlaysAndWins() {
        val s = newState()
        s.recordGame("Pong", true)
        s.recordGame("Pong", false)
        assertEquals(2 to 1, s.gameStats["Pong"])
    }
}

class StreakTest {
    private fun daysAgo(n: Long) = LocalDate.now().minusDays(n)

    @Test fun emptyIsZero() = assertEquals(0, newState().streak())

    @Test fun todayOnlyIsOne() {
        val s = newState(); s.activeDays.add(daysAgo(0))
        assertEquals(1, s.streak())
    }

    @Test fun yesterdayStillCounts() {
        val s = newState(); s.activeDays.add(daysAgo(1))
        assertEquals(1, s.streak())
    }

    @Test fun consecutiveDays() {
        val s = newState(); (0L..2L).forEach { s.activeDays.add(daysAgo(it)) }
        assertEquals(3, s.streak())
    }

    @Test fun gapBreaksTheStreak() {
        val s = newState(); s.activeDays.add(daysAgo(0)); s.activeDays.add(daysAgo(2))
        assertEquals(1, s.streak())
    }

    @Test fun oldActivityOnlyIsZero() {
        val s = newState(); s.activeDays.add(daysAgo(5))
        assertEquals(0, s.streak())
    }
}

class GiftTest {
    private fun sevenDays(s: AppState) = (0L..6L).forEach { s.activeDays.add(LocalDate.now().minusDays(it)) }

    @Test fun notAvailableWithoutStreak() {
        val s = newState()
        assertFalse(s.giftAvailable)
        s.claimGift()
        assertFalse(s.giftClaimed)
        assertEquals(0, s.quantityOwned(GIFT.id))
    }

    @Test fun claimGiftAfterSevenDays() {
        val s = newState(); sevenDays(s)
        assertTrue(s.giftAvailable)
        s.claimGift()
        assertTrue(s.giftClaimed)
        assertTrue(s.giftNotice)
        assertEquals(1, s.quantityOwned(GIFT.id))
        assertFalse(s.giftAvailable)
    }

    @Test fun claimingTwiceGivesOnlyOne() {
        val s = newState(); sevenDays(s)
        s.claimGift(); s.claimGift()
        assertEquals(1, s.quantityOwned(GIFT.id))
    }

    @Test fun testHelperAlwaysLeavesExactlyOneCopyAndNoPoints() {
        val s = newState()
        s.grantSevenDayReward()
        s.grantSevenDayReward()
        assertEquals(1, s.quantityOwned(GIFT.id))
        assertEquals(0, s.points)
        assertTrue(s.giftNotice)
    }
}

class ShopTest {
    @Test fun cannotBuyWithoutEnoughPoints() {
        val s = newState()
        s.points = 10
        assertFalse(s.buy(item("frameblack")))
        assertEquals(10, s.points)
        assertEquals(0, s.quantityOwned("frameblack"))
    }

    @Test fun buyingDecorSpendsPointsAndPlacesIt() {
        val s = newState(); s.points = 200
        assertTrue(s.buy(item("frameblack")))
        assertEquals(120, s.points)
        assertEquals(1, s.quantityOwned("frameblack"))
        assertEquals(listOf("frameblack"), s.placedDecor().map { it.id })
    }

    @Test fun secondCopyGetsItsOwnInstanceId() {
        val s = newState(); s.points = 500
        s.buy(item("plant")); s.buy(item("plant"))
        assertEquals(2, s.quantityOwned("plant"))
        assertEquals(listOf("plant", "plant#2"), s.placedDecor().map { it.id }.sorted())
        assertNotNull(s.activeRoom.positions["plant#2"], "extra copy should be fanned out")
    }

    @Test fun buyingOutfitDoesNotPlaceOrWearIt() {
        val s = newState(); s.points = 200
        assertTrue(s.buy(item("scarf")))
        assertEquals(1, s.quantityOwned("scarf"))
        assertTrue(s.equipped.isEmpty())
        assertTrue(s.placedDecor().isEmpty())
    }

    @Test fun ownedListIncludesDefaultWallpaper() {
        assertTrue("bg_cozy" in newState().owned)
    }

    @Test fun selectBackgroundOnlyWhenOwned() {
        val s = newState()
        val before = s.selectedBackground
        s.selectBackground(ShopItem("bg_x", "X", 0, ItemKind.Background, "x.png"))
        assertEquals(before, s.selectedBackground)
    }

    @Test fun toggleOutfitWearsAndRemoves() {
        val s = newState(); s.points = 500
        s.buy(item("scarf"))
        s.toggleOutfit("scarf")
        assertEquals(listOf("scarf"), s.equipped.toList())
        s.toggleOutfit("scarf")
        assertTrue(s.equipped.isEmpty())
    }

    @Test fun sameSlotOutfitsReplaceEachOther() {
        val s = newState(); s.points = 500
        s.buy(item("scarf")); s.buy(item("bowtie"))
        s.toggleOutfit("scarf"); s.toggleOutfit("bowtie")
        assertEquals(listOf("bowtie"), s.equipped.toList())
    }

    @Test fun differentSlotOutfitsStackUp() {
        val s = newState(); s.points = 500
        s.buy(item("scarf")); s.buy(item("halo"))
        s.toggleOutfit("scarf"); s.toggleOutfit("halo")
        assertEquals(setOf("scarf", "halo"), s.equipped.toSet())
    }

    @Test fun toggleOutfitIgnoresDecorAndUnknown() {
        val s = newState()
        s.toggleOutfit("plant"); s.toggleOutfit("nope")
        assertTrue(s.equipped.isEmpty())
    }

    @Test fun deleteLastCopyRefundsHalfAndRemovesEverywhere() {
        val s = newState(); s.points = 80
        s.buy(item("frameblack"))
        s.deleteOwnedItem("frameblack")
        assertEquals(40, s.points)
        assertEquals(0, s.quantityOwned("frameblack"))
        assertTrue(s.placedDecor().isEmpty())
    }

    @Test fun deleteOneOfTwoCopiesKeepsTheOther() {
        val s = newState(); s.points = 160
        s.buy(item("frameblack")); s.buy(item("frameblack"))
        s.deleteOwnedItem("frameblack")
        assertEquals(1, s.quantityOwned("frameblack"))
        assertEquals(1, s.placedCount("frameblack"))
        assertEquals(40, s.points)
    }

    @Test fun deleteUnownedOrDefaultWallpaperDoesNothing() {
        val s = newState()
        s.deleteOwnedItem("plant")
        s.deleteOwnedItem("bg_cozy")
        assertEquals(1, s.quantityOwned("bg_cozy"))
        assertEquals(0, s.points)
    }
}

class RoomItemsTest {
    private fun stateWith(vararg ids: String): AppState {
        val s = newState(); s.points = 5000
        ids.forEach { s.buy(item(it)) }
        return s
    }

    @Test fun cannotPlaceWithoutFreeCopy() {
        val s = stateWith("plant")
        assertNull(s.placeInActiveRoom("plant"))
    }

    @Test fun removeFromRoomKeepsOwnership() {
        val s = stateWith("plant")
        s.removeFromActiveRoom("plant")
        assertEquals(1, s.quantityOwned("plant"))
        assertEquals(1, s.freeCopies("plant"))
        assertEquals(1, s.stowedDecor().size)
        assertEquals("plant", s.placeInActiveRoom("plant"))
    }

    @Test fun placeUnknownOrNonDecorReturnsNull() {
        val s = stateWith("scarf")
        assertNull(s.placeInActiveRoom("scarf"))
        assertNull(s.placeInActiveRoom("ghost"))
    }

    @Test fun framesStartBehindOtherItems() {
        val s = stateWith("plant", "frameblue")
        assertEquals("frameblue", s.activeRoom.order.first())
    }

    @Test fun bringToFrontAndSendToBack() {
        val s = stateWith("frameblack", "plant")
        s.sendToBack("plant")
        assertEquals("plant", s.activeRoom.order.first())
        s.bringToFront("plant")
        assertEquals("plant", s.activeRoom.order.last())
    }

    @Test fun moveItemIsClampedInsideRoom() {
        val s = newState()
        s.moveItem("x", 5f, -1f)
        assertEquals(0.98f to 0.02f, s.activeRoom.positions["x"])
    }

    @Test fun resizeItemIsClamped() {
        val s = newState()
        s.resizeItem("x", 9f); assertEquals(1.0f, s.activeRoom.sizes["x"])
        s.resizeItem("x", 0f); assertEquals(0.07f, s.activeRoom.sizes["x"])
    }

    @Test fun stretchHeightIsClamped() {
        val s = newState()
        s.stretchHeight("x", 100f); assertEquals(4f, s.activeRoom.stretches["x"])
        s.stretchHeight("x", 0f); assertEquals(0.2f, s.activeRoom.stretches["x"])
    }

    @Test fun stretchWidthKeepsOnScreenHeight() {
        val s = newState()
        val fb = item("frameblack")           // size 0.34
        s.stretchWidth(fb, 0.17f)             // half as wide
        assertEquals(0.17f, s.itemScale(fb), 0.0001f)
        assertEquals(2f, s.itemStretch(fb), 0.0001f)  // twice as tall to compensate
    }

    @Test fun defaultPositionAndScaleComeFromTheItem() {
        val s = newState()
        val p = item("plant")
        assertEquals(p.fx to p.fy, s.itemPosition(p))
        assertEquals(p.fs, s.itemScale(p))
        assertEquals(1f, s.itemStretch(p))
    }

    @Test fun resetRoomClearsCustomisation() {
        val s = stateWith("plant", "frameblack")
        s.moveItem("plant", 0.1f, 0.1f); s.resizeItem("plant", 0.5f)
        s.resetRoom()
        assertTrue(s.activeRoom.positions.isEmpty() && s.activeRoom.sizes.isEmpty())
        assertEquals("frameblack", s.activeRoom.order.first())
    }
}

class RoomsTest {
    @Test fun startsWithOneMainRoom() {
        val s = newState()
        assertEquals(listOf("Main Room"), s.rooms.map { it.name })
    }

    @Test fun addRoomSwitchesToIt() {
        val s = newState()
        s.addRoom("Kitchen")
        assertEquals(2, s.rooms.size)
        assertEquals("Kitchen", s.activeRoom.name)
    }

    @Test fun blankRoomNameGetsDefault() {
        val s = newState()
        s.addRoom("   ")
        assertEquals("Room 2", s.activeRoom.name)
    }

    @Test fun switchRoomIgnoresBadIndex() {
        val s = newState(); s.addRoom("B")
        s.switchRoom(99)
        assertEquals(1, s.currentRoomIndex)
        s.switchRoom(0)
        assertEquals(0, s.currentRoomIndex)
    }

    @Test fun renameCurrentRoom() {
        val s = newState()
        s.renameCurrentRoom("Den"); assertEquals("Den", s.activeRoom.name)
        s.renameCurrentRoom("  "); assertEquals("Den", s.activeRoom.name)
    }

    @Test fun cannotDeleteTheLastRoom() {
        val s = newState()
        s.deleteRoom(0)
        assertEquals(1, s.rooms.size)
    }

    @Test fun deleteRoomFixesCurrentIndex() {
        val s = newState(); s.addRoom("B")
        s.deleteRoom(1)
        assertEquals(1, s.rooms.size)
        assertEquals(0, s.currentRoomIndex)
    }

    @Test fun oneCopyCannotBePlacedInTwoRooms() {
        val s = newState(); s.points = 500
        s.buy(item("plant"))
        s.addRoom("B")
        assertNull(s.placeInActiveRoom("plant"))
    }
}

class SaveLoadTest {
    @Test fun fullRoundTrip() {
        val file = tempFile()
        val a = AppState(file)
        a.points = 1000
        a.fastTimers = true
        a.addTask("Read: a|b;c, d é", 0)
        a.addBullet(0, "part: one, two")
        a.toggleBullet(0, 0)
        a.finishFocus(listOf(0))
        a.recordGame("Cat Dash", true)
        a.buy(item("plant")); a.buy(item("scarf"))
        a.toggleOutfit("scarf")
        a.addRoom("Second")
        a.buy(item("frameblack"))
        a.moveItem("frameblack", 0.4f, 0.6f)
        a.resizeItem("frameblack", 0.5f)
        a.stretchHeight("frameblack", 1.5f)
        a.save()   // move/resize/stretch do not save on their own

        val b = AppState(file); b.load()

        assertEquals(a.points, b.points)
        assertEquals(a.pomodoros, b.pomodoros)
        assertEquals(a.totalTasksCompleted, b.totalTasksCompleted)
        assertTrue(b.fastTimers)
        assertEquals(a.tasks.toList(), b.tasks.toList())
        assertEquals(a.gameStats.toMap(), b.gameStats.toMap())
        assertEquals(a.activeDays.toList(), b.activeDays.toList())
        assertEquals(a.ownedCounts.toMap(), b.ownedCounts.toMap())
        assertEquals(listOf("scarf"), b.equipped.toList())
        assertEquals(listOf("Main Room", "Second"), b.rooms.map { it.name })
        assertEquals(1, b.currentRoomIndex)
        assertEquals(listOf("plant"), b.rooms[0].placedIds.toList())
        assertEquals(listOf("frameblack"), b.rooms[1].placedIds.toList())
        assertEquals(0.4f to 0.6f, b.rooms[1].positions["frameblack"])
        assertEquals(0.5f, b.rooms[1].sizes["frameblack"])
        assertEquals(1.5f, b.rooms[1].stretches["frameblack"])
    }

    @Test fun loadingMissingFileKeepsDefaults() {
        val s = AppState(File("/definitely/not/here/save.properties"))
        s.load()
        assertEquals(0, s.points)
        assertEquals(1, s.rooms.size)
    }

    @Test fun garbageValuesDoNotCrashOrCorrupt() {
        val f = tempFile(); f.writeText("points=abc\npomodoros=-\nroomCount=zzz\n")
        val s = AppState(f); s.load()
        assertEquals(0, s.points)
        assertEquals(1, s.rooms.size)
    }

    @Test fun unknownAndZeroQuantityItemsAreDropped() {
        val f = tempFile(); f.writeText("ownedCounts=frameblack:2,ghost:1,plant:0\n")
        val s = AppState(f); s.load()
        assertEquals(2, s.quantityOwned("frameblack"))
        assertEquals(0, s.quantityOwned("ghost"))
        assertEquals(0, s.quantityOwned("plant"))
        assertEquals(1, s.quantityOwned("bg_cozy"))   // always restored
    }

    @Test fun claimedGiftIsRestoredEvenIfCountIsMissing() {
        val f = tempFile(); f.writeText("giftClaimed=true\n")
        val s = AppState(f); s.load()
        assertEquals(1, s.quantityOwned(GIFT.id))
    }

    @Test fun savedSizesAreClampedOnLoad() {
        val f = tempFile()
        f.writeText("ownedCounts=frameblack:1\nroomCount=1\nroom.0.name=R\nroom.0.placed=frameblack\n" +
                "room.0.sizes=frameblack:5.0\nroom.0.positions=ghost:0.1:0.2\n")
        val s = AppState(f); s.load()
        assertEquals(1.0f, s.rooms[0].sizes["frameblack"])
        assertTrue(s.rooms[0].positions.isEmpty(), "unknown ids must be ignored")
    }

    @Test fun placedItemsYouNoLongerOwnAreDropped() {
        val f = tempFile()
        f.writeText("roomCount=1\nroom.0.name=R\nroom.0.placed=plant\n")
        val s = AppState(f); s.load()
        assertTrue(s.rooms[0].placedIds.isEmpty())
    }

    @Test fun oldSingleRoomSaveIsMigrated() {
        val f = tempFile(); f.writeText("owned=plant\n")
        val s = AppState(f); s.load()
        assertEquals(1, s.rooms.size)
        assertTrue("plant" in s.rooms[0].placedIds)
    }

    @Test fun oldDinoStatsAreMergedIntoCatDash() {
        val f = tempFile(); f.writeText("stats=Dino:3:1,Cat+Dash:2:2\n")
        val s = AppState(f); s.load()
        assertEquals(5 to 3, s.gameStats["Cat Dash"])
        assertNull(s.gameStats["Dino"])
    }

    @Test fun totalTasksCompletedIsRebuiltForOldSaves() {
        val f = tempFile(); f.writeText("tasks=Done+task|1|1|\n")
        val s = AppState(f); s.load()
        assertEquals(1, s.totalTasksCompleted)
    }

    @Test fun saveWritesTheFile() {
        val f = tempFile()
        val s = AppState(f); s.addPoints(7)
        assertTrue(f.isFile)
        assertTrue(f.readText().contains("points=7"))
    }
}
