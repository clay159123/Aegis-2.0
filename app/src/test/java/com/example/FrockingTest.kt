package com.example

import com.example.data.catalog.GameCatalog
import com.example.domain.TacticalCalculator
import com.example.domain.model.*
import org.junit.Assert.*
import org.junit.Test

/** Item 201: frocking an officer to the next rank early. */
class FrockingTest {
    private val base = GameCatalog.initialOperators.first().copy(unlocked = true, status = OperatorStatus.READY, rankSinceDay = -1.0)
    private fun officer(xp: Int, pin: OperatorRank) = base.copy(xp = xp, authorizedTier = RankTier.OFFICER, pinnedRank = pin)

    @Test fun eligibleFromHalfwayOfficersOnly() {
        val half = OperatorRank.CPT.xpRequired + (OperatorRank.MAJ.xpRequired - OperatorRank.CPT.xpRequired) / 2
        assertNull(officer(half - 1, OperatorRank.CPT).frockEligibleRank)
        assertEquals(OperatorRank.MAJ, officer(half, OperatorRank.CPT).frockEligibleRank)
        // Enough XP to pin normally: no frocking
        assertNull(officer(OperatorRank.MAJ.xpRequired, OperatorRank.CPT).frockEligibleRank)
        // COL to BG is a board: no frocking
        assertNull(officer(OperatorRank.BG.xpRequired - 10, OperatorRank.COL).frockEligibleRank)
        // Enlisted and NCOs can't be frocked
        val ssg = base.copy(xp = OperatorRank.SFC.xpRequired - 10, authorizedTier = RankTier.NCO, pinnedRank = OperatorRank.SSG)
        assertNull(ssg.frockEligibleRank)
    }

    @Test fun frockedWearsRankUntilXpCatchesUp() {
        val half = OperatorRank.CPT.xpRequired + (OperatorRank.MAJ.xpRequired - OperatorRank.CPT.xpRequired) / 2
        val f = officer(half, OperatorRank.CPT).copy(pinnedRank = OperatorRank.MAJ, frocked = true)
        assertEquals(OperatorRank.MAJ, f.rank)
        assertTrue(f.isFrocked)
        assertNull(f.frockEligibleRank)
        assertNull(f.pinEligibleRank)
        // Without the frock flag, the same pin is held back to the XP rank
        assertEquals(OperatorRank.CPT, f.copy(frocked = false).rank)
        val caught = f.copy(xp = OperatorRank.MAJ.xpRequired)
        assertEquals(OperatorRank.MAJ, caught.rank)
        assertFalse(caught.isFrocked)
        assertFalse(caught.promotedTo(OperatorRank.LTC).frocked)
    }

    @Test fun costAndPenalty() {
        assertEquals(40, TacticalCalculator.frockPrestigeCost(OperatorRank.LT1))
        assertEquals(60, TacticalCalculator.frockPrestigeCost(OperatorRank.MAJ))
        assertEquals(80, TacticalCalculator.frockPrestigeCost(OperatorRank.COL))
        val school = GameCatalog.missions.first { it.id == "msn_sf_school" }
        val half = OperatorRank.CPT.xpRequired + (OperatorRank.MAJ.xpRequired - OperatorRank.CPT.xpRequired) / 2
        val plain = officer(half, OperatorRank.CPT).copy(pinnedRank = OperatorRank.MAJ)
        val f = plain.copy(frocked = true)
        val a = TacticalCalculator.schoolPassOddsPct(school, plain.copy(pinnedRank = OperatorRank.MAJ, xp = OperatorRank.MAJ.xpRequired), emptyList())
        val b = TacticalCalculator.schoolPassOddsPct(school, f, emptyList())
        assertTrue("frocked odds $b should trail $a", b < a)
    }

    @Test fun onePerSquad() {
        val half = OperatorRank.CPT.xpRequired + (OperatorRank.MAJ.xpRequired - OperatorRank.CPT.xpRequired) / 2
        val a = officer(half, OperatorRank.CPT).copy(id = "a")
        val b = officer(half, OperatorRank.CPT).copy(id = "b", pinnedRank = OperatorRank.MAJ, frocked = true)
        val squad = TacticalSquad(id = "sq", name = "Alpha", memberIds = listOf("a", "b"), leaderId = "a")
        assertNotNull(TacticalCalculator.frockBlockedReason(a, listOf(a, b), listOf(squad)))
        assertNull(TacticalCalculator.frockBlockedReason(a, listOf(a, b.copy(frocked = false, pinnedRank = OperatorRank.CPT)), listOf(squad)))
    }
}
