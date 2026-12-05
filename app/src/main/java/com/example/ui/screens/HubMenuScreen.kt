package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bed
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.Branch
import com.example.data.Business
import com.example.data.StaffRole
import com.example.ui.components.InnkeeperCard
import com.example.ui.components.InnkeeperSectionHeader
import com.example.ui.components.InnkeeperStatusBadge
import com.example.ui.components.StatusTone
import com.example.ui.theme.AppearanceMode

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_POS = "pos"
const val ROUTE_STOCK = "stock"
const val ROUTE_FINANCE = "finance"
const val ROUTE_HUB = "hub"
const val ROUTE_ROOMS = "rooms"
const val ROUTE_STAFF = "staff"
const val ROUTE_CHAT = "chat"
const val ROUTE_PRINTERS = "printers"
const val ROUTE_AI = "ai"

@Composable
fun HubMenuScreen(
    business: Business?,
    branches: List<Branch>,
    activeRole: StaffRole,
    appearanceMode: AppearanceMode,
    offlineMode: Boolean,
    userEmail: String,
    onSelectAppearance: (AppearanceMode) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    onSignOut: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            InnkeeperSectionHeader(
                title = "Operations & Platform Hub",
                subtitle = "${business?.name ?: "Portfolio"} • Signed in as $userEmail"
            )
        }

        item {
            val itemsList = buildList {
                if (activeRole.canManageRooms || activeRole.isOwnerLevel) {
                    add(Triple(ROUTE_ROOMS, "Accommodation, Rooms & Housekeeping", Icons.Outlined.Bed))
                }
                add(Triple(ROUTE_STAFF, "Staff, Multi-Role Switch, Shifts & Invites", Icons.Outlined.Badge))
                add(Triple(ROUTE_CHAT, "Owner–Manager Communication & Approvals", Icons.Outlined.Forum))
                add(Triple(ROUTE_PRINTERS, "Bluetooth Thermal Printers (58mm / 80mm)", Icons.Outlined.Print))
                add(Triple(ROUTE_AI, "Innkeeper AI Operations Intelligence", Icons.Outlined.AutoAwesome))
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsList.forEach { (route, label, icon) ->
                    HubNavCard(
                        icon = icon,
                        title = label,
                        testTag = "hub_nav_$route",
                        onClick = { onNavigate(route) }
                    )
                }
            }
        }

        if (business != null) {
            item {
                InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Business, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Property Branches & Storage Locations", style = MaterialTheme.typography.titleSmall)
                        }
                        branches.forEach { br ->
                            Text(
                                "• ${br.name} (${br.operatingHours}) • Depts: ${br.departments.joinToString()} • Stores: ${br.storageLocations.joinToString()}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (branches.isEmpty()) {
                            Text("Primary branch configured at setup.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            InnkeeperCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Appearance Mode", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppearanceMode.entries.forEach { mode ->
                            FilterChip(
                                selected = appearanceMode == mode,
                                onClick = { onSelectAppearance(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.weight(1f).testTag("settings_appearance_${mode.name.lowercase()}")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline POS Resilience Mode", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Queue orders locally in Room with idempotency keys until synced.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = offlineMode, onCheckedChange = onToggleOfflineMode)
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Outlined.Logout, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out")
            }
        }
    }
}

@Composable
private fun HubNavCard(
    icon: ImageVector,
    title: String,
    testTag: String,
    onClick: () -> Unit
) {
    InnkeeperCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
