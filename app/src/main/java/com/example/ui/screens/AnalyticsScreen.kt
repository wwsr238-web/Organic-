package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CampaignStatus
import com.example.model.ReelCampaign
import com.example.model.TargetCountry
import com.example.model.UiState
import com.example.ui.components.CountryViewsBarChart
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientPrimaryButton
import com.example.ui.components.PolicyIntegrityBanner
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.LocalTier1Colors
import com.example.viewmodel.DashboardViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    viewModel: DashboardViewModel,
    campaignsState: UiState<List<ReelCampaign>>,
    isSubmitting: Boolean,
    modifier: Modifier = Modifier
) {
    val tier1Colors = LocalTier1Colors.current
    var countryFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var insightsTargetCampaign by remember { mutableStateOf<ReelCampaign?>(null) }
    var deleteConfirmCampaign by remember { mutableStateOf<ReelCampaign?>(null) }

    val allCampaigns = (campaignsState as? UiState.Success)?.data.orEmpty()
    val filteredCampaigns = remember(allCampaigns, countryFilter) {
        if (countryFilter == null) allCampaigns
        else allCampaigns.filter { countryFilter in it.targetCountries }
    }

    val authorizedCampaigns = filteredCampaigns.filter { it.hasAuthorizedAnalytics() }
    val totalViews = authorizedCampaigns.sumOf { it.totalVerifiedViews }
    val totalSaves = authorizedCampaigns.sumOf { it.savesCount }
    val totalShares = authorizedCampaigns.sumOf { it.sharesCount }

    val viewsByCountry = remember(authorizedCampaigns) {
        listOf(
            TargetCountry.USA to authorizedCampaigns.sumOf { it.viewsUsa },
            TargetCountry.UK to authorizedCampaigns.sumOf { it.viewsUk },
            TargetCountry.GERMANY to authorizedCampaigns.sumOf { it.viewsGermany },
            TargetCountry.CANADA to authorizedCampaigns.sumOf { it.viewsCanada },
            TargetCountry.AUSTRALIA to authorizedCampaigns.sumOf { it.viewsAustralia }
        )
    }

    val topAgeGroup = authorizedCampaigns
        .mapNotNull { it.topAgeGroup.takeIf { age -> age.isNotBlank() } }
        .groupingBy { it }
        .eachCount()
        .maxByOrNull { it.value }
        ?.key

    val avgFemalePct = authorizedCampaigns
        .filter { it.audienceFemalePct + it.audienceMalePct > 0L }
        .takeIf { it.isNotEmpty() }
        ?.map { it.audienceFemalePct }
        ?.average()
        ?.toInt()
    val avgMalePct = if (avgFemalePct != null) (100 - avgFemalePct).coerceIn(0, 100) else null

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Country Analytics & History",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Authorized Instagram Insights — zero fabricated statistics",
                        style = MaterialTheme.typography.bodySmall,
                        color = tier1Colors.cyanAccent
                    )
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = countryFilter == null,
                            onClick = { countryFilter = null },
                            label = { Text("All Tier-1") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("analytics_filter_all")
                        )
                    }
                    items(TargetCountry.entries) { country ->
                        FilterChip(
                            selected = countryFilter == country.displayName,
                            onClick = {
                                countryFilter = if (countryFilter == country.displayName) null else country.displayName
                            },
                            label = { Text("${country.flagEmoji} ${country.displayName}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("analytics_filter_${country.code.lowercase()}")
                        )
                    }
                }
            }

            item {
                GlassCard(highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Authorized Total Views",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (authorizedCampaigns.isEmpty()) "Pending Insights" else formatCompactCount(totalViews),
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (authorizedCampaigns.isNotEmpty()) {
                                tier1Colors.verifiedGreen.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Verified,
                                    contentDescription = null,
                                    tint = if (authorizedCampaigns.isNotEmpty()) tier1Colors.verifiedGreen else tier1Colors.cautionAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (authorizedCampaigns.isNotEmpty()) {
                                        "${authorizedCampaigns.size} Verified"
                                    } else {
                                        "Not Connected"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (authorizedCampaigns.isNotEmpty()) tier1Colors.verifiedGreen else tier1Colors.cautionAmber
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (authorizedCampaigns.isEmpty()) {
                        Text(
                            text = "No authorized Instagram Insights recorded yet for this selection. Connect a Meta Graph API token or log verified metrics from your Instagram Professional Dashboard on any campaign below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        CountryViewsBarChart(viewsByCountry = viewsByCountry)
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MetricMiniCard(
                                icon = Icons.Rounded.Bookmark,
                                label = "Verified Saves",
                                value = formatCompactCount(totalSaves),
                                modifier = Modifier.weight(1f)
                            )
                            MetricMiniCard(
                                icon = Icons.Rounded.Share,
                                label = "Verified Shares",
                                value = formatCompactCount(totalShares),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Text(
                        text = "Audience Demographics",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (topAgeGroup == null && avgFemalePct == null) {
                        Text(
                            text = "Age & gender demographics appear once authorized Instagram Insights are synced or imported.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        if (topAgeGroup != null) {
                            Text(
                                text = "Primary Age Bracket: $topAgeGroup",
                                style = MaterialTheme.typography.titleSmall,
                                color = tier1Colors.cyanAccent
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        if (avgFemalePct != null && avgMalePct != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Female $avgFemalePct%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tier1Colors.violetAccent
                                )
                                Text(
                                    text = "Male $avgMalePct%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = tier1Colors.cyanAccent
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { avgFemalePct / 100f },
                                color = tier1Colors.violetAccent,
                                trackColor = tier1Colors.cyanAccent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            )
                        }
                    }
                }
            }

            item {
                PolicyIntegrityBanner(
                    title = "Authentic Metrics Policy",
                    body = "Tier1 Reach displays 0 / Pending until authorized Instagram Insights are synced or logged by the creator. We never generate estimated or synthetic view counts."
                )
            }

            item {
                Text(
                    text = "Campaign History (${filteredCampaigns.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            when (campaignsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = tier1Colors.cyanAccent)
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        GlassCard {
                            Text(
                                text = campaignsState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (filteredCampaigns.isEmpty()) {
                        item {
                            GlassCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Analytics,
                                        contentDescription = null,
                                        tint = tier1Colors.cyanAccent,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "No Campaigns Match Filter",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground
                                    )
                                    Text(
                                        text = "Submit a Reel from the Dashboard tab to track performance and verified country metrics.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredCampaigns, key = { it.id }) { campaign ->
                            CampaignHistoryCard(
                                campaign = campaign,
                                onLogOrSyncInsights = { insightsTargetCampaign = campaign },
                                onTogglePause = {
                                    val targetStatus = if (campaign.parsedStatus() == CampaignStatus.ACTIVE) {
                                        CampaignStatus.PAUSED
                                    } else {
                                        CampaignStatus.ACTIVE
                                    }
                                    viewModel.updateCampaignStatus(campaign.id, targetStatus)
                                },
                                onArchive = {
                                    viewModel.updateCampaignStatus(campaign.id, CampaignStatus.ARCHIVED)
                                },
                                onDelete = { deleteConfirmCampaign = campaign }
                            )
                        }
                    }
                }
            }
        }
    }

    val targetForSheet = insightsTargetCampaign
    if (targetForSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { insightsTargetCampaign = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            AuthorizedInsightsSheetContent(
                campaign = targetForSheet,
                isSubmitting = isSubmitting,
                onSaveManual = { total, usa, uk, de, ca, au, age, fPct, mPct, saves, shares ->
                    viewModel.saveManualVerifiedAnalytics(
                        campaignId = targetForSheet.id,
                        totalViews = total,
                        usa = usa,
                        uk = uk,
                        germany = de,
                        canada = ca,
                        australia = au,
                        topAgeGroup = age,
                        femalePct = fPct,
                        malePct = mPct,
                        saves = saves,
                        shares = shares
                    )
                    insightsTargetCampaign = null
                },
                onSyncGraphApi = { mediaId, token ->
                    viewModel.syncMetaGraphInsights(targetForSheet, mediaId, token)
                    insightsTargetCampaign = null
                }
            )
        }
    }

    val deleteTarget = deleteConfirmCampaign
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deleteConfirmCampaign = null },
            title = { Text("Delete Campaign?") },
            text = { Text("Remove \"${deleteTarget.title}\" and its saved discovery & analytics records from your history?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteCampaign(deleteTarget.id)
                        deleteConfirmCampaign = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmCampaign = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun MetricMiniCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val tier1Colors = LocalTier1Colors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, tier1Colors.borderStroke)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tier1Colors.cyanAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CampaignHistoryCard(
    campaign: ReelCampaign,
    onLogOrSyncInsights: () -> Unit,
    onTogglePause: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val tier1Colors = LocalTier1Colors.current
    val status = campaign.parsedStatus()
    GlassCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = campaign.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = campaign.reelUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = tier1Colors.cyanAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = status.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = when (status) {
                        CampaignStatus.ACTIVE -> tier1Colors.verifiedGreen
                        CampaignStatus.PAUSED -> tier1Colors.cautionAmber
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Edge: ${campaign.cdnEdgeRegion} (${campaign.cdnLatencyMs}ms)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = if (campaign.hasAuthorizedAnalytics()) {
                    "${formatCompactCount(campaign.totalVerifiedViews)} verified views"
                } else {
                    "Insights: Pending"
                },
                style = MaterialTheme.typography.labelMedium,
                color = if (campaign.hasAuthorizedAnalytics()) tier1Colors.verifiedGreen else tier1Colors.cautionAmber
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (status != CampaignStatus.ARCHIVED) {
                OutlinedButton(
                    onClick = onLogOrSyncInsights,
                    modifier = Modifier.testTag("sync_insights_${campaign.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sync / Log Insights")
                }

                IconButton(
                    onClick = onTogglePause,
                    modifier = Modifier.testTag("toggle_status_${campaign.id}")
                ) {
                    Icon(
                        imageVector = if (status == CampaignStatus.ACTIVE) Icons.Rounded.PauseCircle else Icons.Rounded.PlayCircle,
                        contentDescription = if (status == CampaignStatus.ACTIVE) "Pause Campaign" else "Resume Campaign",
                        tint = tier1Colors.cyanAccent
                    )
                }

                IconButton(
                    onClick = onArchive,
                    modifier = Modifier.testTag("archive_${campaign.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Archive,
                        contentDescription = "Archive Campaign",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_${campaign.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete Campaign",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun AuthorizedInsightsSheetContent(
    campaign: ReelCampaign,
    isSubmitting: Boolean,
    onSaveManual: (
        total: Long,
        usa: Long,
        uk: Long,
        germany: Long,
        canada: Long,
        australia: Long,
        ageGroup: String,
        femalePct: Long,
        malePct: Long,
        saves: Long,
        shares: Long
    ) -> Unit,
    onSyncGraphApi: (mediaId: String, token: String) -> Unit
) {
    val tier1Colors = LocalTier1Colors.current
    var selectedTab by remember { mutableIntStateOf(0) }

    var totalStr by remember { mutableStateOf(campaign.totalVerifiedViews.takeIf { it > 0 }?.toString().orEmpty()) }
    var usaStr by remember { mutableStateOf(campaign.viewsUsa.takeIf { it > 0 }?.toString().orEmpty()) }
    var ukStr by remember { mutableStateOf(campaign.viewsUk.takeIf { it > 0 }?.toString().orEmpty()) }
    var deStr by remember { mutableStateOf(campaign.viewsGermany.takeIf { it > 0 }?.toString().orEmpty()) }
    var caStr by remember { mutableStateOf(campaign.viewsCanada.takeIf { it > 0 }?.toString().orEmpty()) }
    var auStr by remember { mutableStateOf(campaign.viewsAustralia.takeIf { it > 0 }?.toString().orEmpty()) }
    var ageStr by remember { mutableStateOf(campaign.topAgeGroup.ifBlank { "25-34" }) }
    var femaleStr by remember { mutableStateOf(campaign.audienceFemalePct.takeIf { it > 0 }?.toString() ?: "50") }
    var savesStr by remember { mutableStateOf(campaign.savesCount.takeIf { it > 0 }?.toString().orEmpty()) }
    var sharesStr by remember { mutableStateOf(campaign.sharesCount.takeIf { it > 0 }?.toString().orEmpty()) }

    var igMediaId by remember { mutableStateOf("") }
    var metaToken by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Authorized Insights: ${campaign.title}",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Verified Insights") }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Meta Graph API") }
            )
        }

        if (selectedTab == 0) {
            Text(
                text = "Enter actual numbers directly from your Instagram Professional Insights dashboard.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            NumberField("Total Verified Views", totalStr) { totalStr = it }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("USA Views", usaStr, Modifier.weight(1f)) { usaStr = it }
                NumberField("UK Views", ukStr, Modifier.weight(1f)) { ukStr = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Germany Views", deStr, Modifier.weight(1f)) { deStr = it }
                NumberField("Canada Views", caStr, Modifier.weight(1f)) { caStr = it }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Australia Views", auStr, Modifier.weight(1f)) { auStr = it }
                OutlinedTextField(
                    value = ageStr,
                    onValueChange = { ageStr = it },
                    label = { Text("Top Age Group") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField("Female %", femaleStr, Modifier.weight(1f)) { femaleStr = it }
                NumberField("Saves", savesStr, Modifier.weight(1f)) { savesStr = it }
                NumberField("Shares", sharesStr, Modifier.weight(1f)) { sharesStr = it }
            }

            GradientPrimaryButton(
                text = "Save Verified Country Analytics",
                onClick = {
                    val fPct = (femaleStr.toLongOrNull() ?: 50L).coerceIn(0L, 100L)
                    onSaveManual(
                        totalStr.toLongOrNull() ?: 0L,
                        usaStr.toLongOrNull() ?: 0L,
                        ukStr.toLongOrNull() ?: 0L,
                        deStr.toLongOrNull() ?: 0L,
                        caStr.toLongOrNull() ?: 0L,
                        auStr.toLongOrNull() ?: 0L,
                        ageStr.ifBlank { "25-34" },
                        fPct,
                        100L - fPct,
                        savesStr.toLongOrNull() ?: 0L,
                        sharesStr.toLongOrNull() ?: 0L
                    )
                },
                testTag = "save_verified_analytics_button"
            )
        } else {
            Text(
                text = "Connect an official Meta Graph API v21.0 User/Page OAuth token with instagram_manage_insights permission. Never enter your Instagram password.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = igMediaId,
                onValueChange = { igMediaId = it },
                label = { Text("IG Media ID (Numeric)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = metaToken,
                onValueChange = { metaToken = it },
                label = { Text("Meta Graph API Access Token") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            GradientPrimaryButton(
                text = if (isSubmitting) "Syncing Meta Graph API..." else "Fetch Authorized Insights",
                onClick = { onSyncGraphApi(igMediaId, metaToken) },
                enabled = !isSubmitting,
                icon = Icons.Rounded.Sync,
                testTag = "fetch_meta_graph_button"
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next -> onValueChange(next.filter { it.isDigit() }) },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier
    )
}
