package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AbmsStrings
import com.example.model.AppLanguage
import com.example.model.ManualGuideSection
import com.example.ui.components.AbmsCard
import com.example.ui.components.AbmsLogoImage
import com.example.ui.components.AbmsSectionHeading
import com.example.ui.theme.AbmsBlackText
import com.example.ui.theme.AbmsDarkBorder
import com.example.ui.theme.AbmsGold
import com.example.ui.theme.AbmsNavy
import com.example.ui.theme.AbmsNavySurface
import kotlinx.coroutines.delay

@Composable
fun UserManualScreen(
    lang: AppLanguage,
    initialScreenKey: String?,
    onToggleLanguage: () -> Unit,
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedSectionId by remember(initialScreenKey) {
        val matched = AbmsStrings.manualSections.firstOrNull {
            it.screenKey.equals(initialScreenKey, ignoreCase = true) ||
                it.id.equals(initialScreenKey, ignoreCase = true)
        }
        mutableStateOf(matched?.id)
    }

    val filteredSections = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isBlank()) AbmsStrings.manualSections
        else AbmsStrings.manualSections.filter { sec ->
            sec.titleEn.lowercase().contains(q) ||
                sec.titleUr.lowercase().contains(q) ||
                sec.searchKeywords.lowercase().contains(q) ||
                sec.summaryEn.lowercase().contains(q) ||
                sec.summaryUr.lowercase().contains(q) ||
                sec.stepsEn.any { it.lowercase().contains(q) } ||
                sec.stepsUr.any { it.lowercase().contains(q) }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AbmsNavy)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header with Logo, Title, Language Switch, Back
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(AbmsNavy)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("manual_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = AbmsGold)
            }
            AbmsLogoImage(size = 32.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = AbmsStrings.t(lang, "ABMS User Manual", "ABMS یوزر مینول"),
                color = AbmsGold,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(AbmsGold)
                    .clickable(onClick = onToggleLanguage)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("manual_language_toggle")
            ) {
                Text(
                    text = if (lang == AppLanguage.EN) "اردو" else "EN",
                    color = AbmsBlackText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        HorizontalDivider(color = AbmsGold.copy(alpha = 0.5f))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AbmsCard {
                AbmsSectionHeading(AbmsStrings.t(lang, "SEARCH USER GUIDE", "یوزر گائیڈ تلاش کریں"))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = {
                        Text(
                            AbmsStrings.t(
                                lang,
                                "Search guide (e.g. 'Sale kaise karein', 'QR', 'Backup')",
                                "گائیڈ تلاش کریں (مثلاً Sale kaise karein)"
                            )
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AbmsGold) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_search_input")
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredSections.isEmpty()) {
                    item {
                        AbmsCard {
                            Text(
                                AbmsStrings.t(lang, "No matching manual topic found.", "کوئی متعلقہ موضوع نہیں ملا۔"),
                                color = Color(0xFFCBD5E1)
                            )
                        }
                    }
                } else {
                    items(filteredSections, key = { it.id }) { section ->
                        val expanded = selectedSectionId == section.id || filteredSections.size == 1
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = AbmsNavySurface),
                            border = BorderStroke(1.dp, if (expanded) AbmsGold else AbmsDarkBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedSectionId = if (selectedSectionId == section.id) null else section.id
                                        }
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (lang == AppLanguage.UR) section.titleUr else section.titleEn,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = AbmsGold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (expanded) "▼" else "▶",
                                        color = AbmsGold
                                    )
                                }
                                if (expanded) {
                                    HorizontalDivider(thickness = 0.8.dp, color = AbmsDarkBorder)
                                    ManualSectionDetail(section = section, lang = lang)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualSectionDetail(section: ManualGuideSection, lang: AppLanguage) {
    val steps = if (lang == AppLanguage.UR) section.stepsUr else section.stepsEn
    val nodes = if (lang == AppLanguage.UR) section.visualNodesUr else section.visualNodesEn
    val summary = if (lang == AppLanguage.UR) section.summaryUr else section.summaryEn

    var activeStepIndex by remember(section.id) { mutableIntStateOf(0) }
    var isPlaying by remember(section.id) { mutableStateOf(true) }

    LaunchedEffect(section.id, isPlaying, steps.size) {
        while (isPlaying && steps.isNotEmpty()) {
            delay(2200L)
            activeStepIndex = (activeStepIndex + 1) % steps.size
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(summary, style = MaterialTheme.typography.bodyMedium, color = Color.White)

        // Interactive Video-Style Animated Walkthrough + Visual Picture Diagram
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(AbmsNavy, RoundedCornerShape(8.dp))
                .border(1.dp, AbmsGold.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = AbmsStrings.t(lang, "Interactive Walkthrough Preview", "ویڈیو گائیڈ اور تصویر"),
                    color = AbmsGold,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { isPlaying = !isPlaying }, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Play/Pause Walkthrough",
                        tint = AbmsGold
                    )
                }
                IconButton(
                    onClick = { activeStepIndex = (activeStepIndex + 1) % steps.size.coerceAtLeast(1) },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(Icons.Default.SkipNext, contentDescription = "Next Step", tint = AbmsGold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                nodes.forEachIndexed { idx, nodeLabel ->
                    val isActive = idx == (activeStepIndex % nodes.size.coerceAtLeast(1))
                    val boxColor by animateColorAsState(
                        if (isActive) AbmsGold else AbmsNavySurface,
                        label = "nodeColor"
                    )
                    val txtColor = if (isActive) AbmsBlackText else Color.White
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .background(boxColor, RoundedCornerShape(6.dp))
                            .border(1.dp, AbmsGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                            .clickable { activeStepIndex = idx.coerceAtMost(steps.lastIndex.coerceAtLeast(0)) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${idx + 1}. $nodeLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = txtColor,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 2
                        )
                    }
                }
            }

            if (steps.isNotEmpty()) {
                Text(
                    text = "Step ${activeStepIndex + 1}/${steps.size}: ${steps[activeStepIndex]}",
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        steps.forEachIndexed { idx, stepText ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = "${idx + 1}. ",
                    color = AbmsGold,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = stepText,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )
            }
        }
    }
}
