package com.example.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodel.AppViewModel

private val Ink = Color(0xFF101828)
private val Muted = Color(0xFF667085)
private val Mint = Color(0xFFB7F7D8)
private val Violet = Color(0xFF7657E8)

@Composable
fun DashboardScreen(
    viewModel: AppViewModel,
    onNavigateToMetaConnection: () -> Unit = {},
    onNavigateToOpportunities: () -> Unit = {},
    onNavigateToQueue: () -> Unit = {},
    onNavigateToReels: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val draftCount by viewModel.draftContentCount.collectAsState()
    val reviewCount by viewModel.reviewRequiredCount.collectAsState()
    val approvedCount by viewModel.approvedContentCount.collectAsState()
    val failedCount by viewModel.failedContentCount.collectAsState()
    val memeCount by viewModel.memeCount.collectAsState()
    val reelCount by viewModel.reelCount.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF5F6FA))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("MYTHIKANA", color = Violet, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("Agent Command Center", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                Text("Your brand's daily creative operations", color = Muted, fontSize = 13.sp)
            }
            Surface(color = Color(0xFFE9E5FF), shape = RoundedCornerShape(16.dp), modifier = Modifier.size(48.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "MyThikana AI", tint = Violet, modifier = Modifier.size(26.dp))
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth().testTag("dashboard_header_card"),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Column(
                modifier = Modifier.background(Brush.linearGradient(listOf(Color(0xFF172554), Color(0xFF45328A), Color(0xFF7048C8))))
                    .padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color(0x33FFFFFF), shape = CircleShape) {
                        Text("TODAY'S MISSION", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(if (isScanning) "Preparing…" else "Ready to create", color = Mint, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(16.dp))
                Text("Make MyThikana\nimpossible to ignore.", color = Color.White, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Text("Create useful, original content that helps travellers discover stays and helps property owners get direct enquiries.", color = Color(0xFFE5E7EB), fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Button(onClick = onNavigateToQueue, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF12352A))) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Review content")
                    }
                    OutlinedButton(onClick = onNavigateToOpportunities, colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
                        Text("Explore trends")
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Needs review", reviewCount.toString(), "Awaiting your approval", Color(0xFFFFF1D6), Modifier.weight(1f))
            MetricTile("Draft library", draftCount.toString(), "Saved on this device", Color(0xFFE9E5FF), Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Approved", approvedCount.toString(), "Ready for your action", Color(0xFFDDF8EB), Modifier.weight(1f))
            MetricTile("Needs attention", failedCount.toString(), "Failed or blocked", Color(0xFFFFE4E6), Modifier.weight(1f))
        }

        SectionHeading("YOUR SPECIALIST TEAM", "Agent roles and current readiness")
        AgentRow("1. Trend Scout", "Finds current topics and references", Icons.Default.Search, "Needs live source")
        AgentRow("2. Research Agent", "Collects source-backed facts and trend context", Icons.Default.AutoAwesome, "Needs live research API")
        AgentRow("3. Fact Checker", "Checks claims before content is approved", Icons.Default.Shield, "Review gate")
        AgentRow("4. Meme Creator", "Creates MyThikana-first meme drafts", Icons.Default.Palette, "$memeCount saved")
        AgentRow("5. Reel Director", "Plans scenes and assembles phone footage", Icons.Default.Movie, "$reelCount saved")
        AgentRow("6. Brand Guardian", "Keeps copy aligned with direct-owner-contact model", Icons.Default.CheckCircle, "Rules enabled")
        AgentRow("7. Audience Analyst", "Studies audience response and content fit", Icons.Default.QueryStats, "Needs platform data")
        AgentRow("8. Quality Checker", "Reviews clarity, originality and policy before approval", Icons.Default.CheckCircle, "Pre-publish review")
        AgentRow("9. Publisher Agent", "Publishes only after your approval and valid API access", Icons.Default.Share, "Approval + API required")
        AgentRow("10. Growth Analyst", "Learns from connected platform performance", Icons.Default.QueryStats, "Needs analytics")

        SectionHeading("CONTENT WORKSPACE", "Create, inspect and export")
        WorkspaceAction("Content Library", "Preview, copy, download and manually share drafts", Icons.Default.Share, onNavigateToQueue)
        WorkspaceAction("Reel Studio", "Build a vertical Reel from your clips and captions", Icons.Default.Movie, onNavigateToReels)
        WorkspaceAction("Trend Research", "Explore opportunities and source-backed topics", Icons.Default.Search, onNavigateToOpportunities)

        Card(
            modifier = Modifier.fillMaxWidth().testTag("dashboard_status_badge"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudOff, contentDescription = null, tint = Color(0xFFB54708))
                    Spacer(Modifier.width(8.dp))
                    Text("Publishing connection", color = Ink, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text("Social accounts are not assumed to be connected. Connect an eligible account before enabling automatic publishing.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onNavigateToMetaConnection, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Manage account connections")
                }
                Text("Public posts always require your approval. Trend research and platform analytics need live integrations.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MetricTile(title: String, value: String, note: String, tint: Color, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp)) {
            Text(title, color = Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text(value, color = Ink, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
            Surface(color = tint, shape = RoundedCornerShape(8.dp)) {
                Text(note, color = Ink, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp))
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column {
        Text(title, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
        Text(subtitle, color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun AgentRow(name: String, description: String, icon: androidx.compose.ui.graphics.vector.ImageVector, state: String) {
    Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = Color(0xFFF0EDFF), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = Violet) }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(description, color = Muted, fontSize = 10.sp)
            }
            Text(state, color = Muted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun WorkspaceAction(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = Violet, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Muted, fontSize = 11.sp)
            }
            Text("OPEN  ›", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
