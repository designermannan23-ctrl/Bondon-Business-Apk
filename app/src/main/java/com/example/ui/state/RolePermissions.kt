package com.example.ui.state

import com.example.BondhonApp
import com.example.data.model.UserProfile
import com.example.data.model.UserRole

data class RolePermissions(
    val role: UserRole,
    val canAccessAdminPanel: Boolean,
    val canManageMembersAndCommittee: Boolean,
    val canManageBusinesses: Boolean,
    val canEnterBusinessIncomeExpense: Boolean,
    val canCollectDuesAndInstallments: Boolean,
    val canViewAccountingAndReconcile: Boolean,
    val canApprovePendingTransactions: Boolean,
    val canApproveLoans: Boolean,
    val canDistributeProfit: Boolean,
    val canManageMeetingsAndNotices: Boolean,
    val canManageRolesAndSystem: Boolean,
    val canViewAuditLogs: Boolean,
    val assignedBusinessIds: List<String>
) {
    companion object {
        fun fromProfile(uid: String, profile: UserProfile?): RolePermissions {
            val effectiveRole = if (uid == BondhonApp.SUPER_ADMIN_UID) {
                UserRole.SUPER_ADMIN
            } else {
                profile?.userRole ?: UserRole.MEMBER
            }
            val isSuper = effectiveRole == UserRole.SUPER_ADMIN
            val isAdmin = isSuper || effectiveRole == UserRole.ADMIN
            val isCommittee = isAdmin || effectiveRole == UserRole.COMMITTEE
            val isAccountant = isAdmin || effectiveRole == UserRole.ACCOUNTANT
            val isBizManager = isAdmin || effectiveRole == UserRole.BUSINESS_MANAGER
            val isCollector = isAdmin || effectiveRole == UserRole.COLLECTOR

            return RolePermissions(
                role = effectiveRole,
                canAccessAdminPanel = effectiveRole != UserRole.MEMBER,
                canManageMembersAndCommittee = isCommittee,
                canManageBusinesses = isAdmin,
                canEnterBusinessIncomeExpense = isBizManager || isAccountant,
                canCollectDuesAndInstallments = isCollector || isAccountant,
                canViewAccountingAndReconcile = isAccountant,
                canApprovePendingTransactions = isAccountant,
                canApproveLoans = isCommittee,
                canDistributeProfit = isAdmin,
                canManageMeetingsAndNotices = isCommittee,
                canManageRolesAndSystem = isSuper,
                canViewAuditLogs = isSuper,
                assignedBusinessIds = profile?.assignedBusinessIds ?: emptyList()
            )
        }
    }
}
