package com.example

import com.example.core.PoishaUtils
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.state.RolePermissions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun poishaFormattingAndParsingAreExact() {
        assertEquals("৳১,২৫০.৫০", PoishaUtils.formatTaka(125050L))
        assertEquals("৳১,০০,০০০", PoishaUtils.formatTaka(10000000L, showDecimal = false))
        assertEquals(125050L, PoishaUtils.parseTakaToPoisha("১২৫০.৫০"))
        assertEquals(50000L, PoishaUtils.parseTakaToPoisha("৳500"))
    }

    @Test
    fun nidMaskingHidesMiddleDigits() {
        assertEquals("১৯******৮৯০", PoishaUtils.maskNid("19901234567890"))
    }

    @Test
    fun superAdminUidAlwaysGetsFullPermissions() {
        val perms = RolePermissions.fromProfile(BondhonApp.SUPER_ADMIN_UID, null)
        assertEquals(UserRole.SUPER_ADMIN, perms.role)
        assertTrue(perms.canManageRolesAndSystem)
        assertTrue(perms.canViewAuditLogs)
        assertTrue(perms.canDistributeProfit)
    }

    @Test
    fun memberRoleIsStrictlyRestrictedFromAdminPanels() {
        val profile = UserProfile(uid = "user_1", role = UserRole.MEMBER.key, active = true)
        val perms = RolePermissions.fromProfile("user_1", profile)
        assertEquals(UserRole.MEMBER, perms.role)
        assertFalse(perms.canAccessAdminPanel)
        assertFalse(perms.canApprovePendingTransactions)
        assertFalse(perms.canManageMembersAndCommittee)
        assertFalse(perms.canViewAuditLogs)
    }
}
