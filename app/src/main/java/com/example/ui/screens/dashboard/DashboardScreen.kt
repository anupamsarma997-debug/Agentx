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

private val Ink = Color(0xFF17152B)
private val Muted = Color(0xFF77758A)
private val Canvas = Color(0xFFF6F5FA)
private val Violet = Color(0xFF7657E8)
private val Mint = Color(0xFFBDF5D7)
private val Line = Color(0xFFECEAF2)

@Composable
fun DashboardScreen(
    viewModel: AppViewModel,
    onNavigateToMetaConnection: () -> Unit = {},
    onNavigateToOpportunities: () -> Unit = {},
    onNavigateToQueue: () -> Unit = {},
    onNavigateToReels: () -> Unit = {},
    onRunAgents: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val draftCount by viewModel.draftContentCount.collectAsState()
    val reviewCount by viewModel.reviewRequiredCount.collectAsState()
    val approvedCount by viewModel.approvedContentCount.collectAsState()
    val failedCount by viewModel.failedContentCount.collectAsState()
    val isScanning by viewModel.isScanning.collectAsState()
    val isAgentWorkflowRunning by viewModel.isAgentWorkflowRunning.collectAsState()
    val agentRunStatus by viewModel.agentRunStatus.collectAsState()
    val lastAgentRunSummary by viewModel.lastAgentRunSummary.collectAsState()
    val hasCompletedRun = !lastAgentRunSummary.isNullOrBlank()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Brand header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(46.dp),
                shape = RoundedCornerShape(15.dp),
                color = Violet
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = "MyThikana AI", tint = Color.White, modifier = Modifier.size(25.dp))
                }
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text("MYTHIKANA", color = Violet, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                Text("AI Agent Command Center", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
            }
            Surface(color = Color.White, shape = CircleShape, shadowElevation = 2.dp) {
                Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(if (isScanning) Color(0xFFE7A23B) else Color(0xFF36A875)))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isScanning || isAgentWorkflowRunning) "Working" else "Control", color = Ink, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Hero / primary action
        Card(
            modifier = Modifier.fillMaxWidth().testTag("dashboard_header_card"),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Column(
                modifier = Modifier
                    .background(Brush.linearGradient(listOf(Color(0xFF19152F), Color(0xFF3B286F), Color(0xFF7657E8))))
                    .padding(21.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color(0x26FFFFFF), shape = RoundedCornerShape(50)) {
                        Text("AUTONOMOUS SOCIAL WORKSPACE", color = Mint, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(if (isAgentWorkflowRunning) "LIVE WORKFLOW" else if (hasCompletedRun) "LAST RUN SAVED" else "AWAITING FIRST RUN", color = Color(0xFFDCD5FF), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(17.dp))
                Text("Your AI team.\nOne command.", color = Color.White, fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Research trends, verify facts, create MyThikana content and prepare it for your approval—all from one workspace.",
                    color = Color(0xFFE5E1F2), fontSize = 12.sp, lineHeight = 18.sp
                )
                Spacer(Modifier.height(19.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Button(
                        onClick = onNavigateToQueue,
                        colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Color(0xFF173B2C)),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Review drafts", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onNavigateToOpportunities,
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                    ) { Text("Find trends") }
                }
            }
        }

        // Live content snapshot
        SectionHeading("CONTENT SNAPSHOT", "Your real saved-content counts")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("To review", reviewCount.toString(), "Your approval needed", Color(0xFFFFF0D8), Modifier.weight(1f), "01")
            MetricTile("Draft library", draftCount.toString(), "Saved drafts", Color(0xFFECE7FF), Modifier.weight(1f), "02")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MetricTile("Approved", approvedCount.toString(), "Ready for your action", Color(0xFFE0F6EA), Modifier.weight(1f), "03")
            MetricTile("Attention", failedCount.toString(), "Failed or blocked", Color(0xFFFFE7E8), Modifier.weight(1f), "04")
        }

        // Actual coordinated workflow status and manual run control
        SectionHeading("MISSION CONTROL", "See the real workflow state—not decorative agent labels")
        Card(
            modifier = Modifier.fillMaxWidth().testTag("agent_workflow_card"),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Text(if (isAgentWorkflowRunning) "THE CLOUD TEAM IS PROCESSING THIS RUN" else if (hasCompletedRun) "LATEST WORKFLOW RESULT" else "NO VERIFIED CLOUD RUN YET", color = Violet, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                Spacer(Modifier.height(6.dp))
                Text(agentRunStatus, color = Ink, fontSize = 12.sp, lineHeight = 19.sp)
                if (!lastAgentRunSummary.isNullOrBlank()) {
                    Spacer(Modifier.height(7.dp))
                    Surface(
                        color = Color(0xFFF0EDFF),
                        shape = RoundedCornerShape(11.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "LAST RUN  •  $lastAgentRunSummary",
                            color = Color(0xFF493A82),
                            fontSize = 10.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = onRunAgents,
                    enabled = !isAgentWorkflowRunning,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Violet)
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text(if (isAgentWorkflowRunning) "Agents working…" else "Run all 10 agents")
                }
                Text(
                    "The team creates drafts only. Publishing remains locked until you approve content.",
                    color = Muted, fontSize = 10.sp, lineHeight = 15.sp
                )
            }
        }

        // Ten-role team
        SectionHeading("YOUR SPECIALIST TEAM", "10 roles • status changes only when the workflow reports it")
        AgentCardRow(AgentInfo("01", "Trend Scout", "Find current social trends", Icons.Default.Search), AgentInfo("02", "Research Agent", "Collect source-backed context", Icons.Default.AutoAwesome), isAgentWorkflowRunning, hasCompletedRun)
        AgentCardRow(AgentInfo("03", "Fact Checker", "Check claims against evidence", Icons.Default.Shield), AgentInfo("04", "Meme Creator", "Create original brand memes", Icons.Default.Palette), isAgentWorkflowRunning, hasCompletedRun)
        AgentCardRow(AgentInfo("05", "Reel Director", "Plan Reels and edit supplied clips", Icons.Default.Movie), AgentInfo("06", "Brand Guardian", "Protect brand accuracy", Icons.Default.CheckCircle), isAgentWorkflowRunning, hasCompletedRun)
        AgentCardRow(AgentInfo("07", "Audience Analyst", "Understand audience signals", Icons.Default.QueryStats), AgentInfo("08", "Quality Checker", "Review quality before approval", Icons.Default.CheckCircle), isAgentWorkflowRunning, hasCompletedRun)
        AgentCardRow(AgentInfo("09", "Publisher Agent", "Prepare approved content for publishing", Icons.Default.Share), AgentInfo("10", "Growth Analyst", "Learn from performance data", Icons.Default.QueryStats), isAgentWorkflowRunning, hasCompletedRun)

        // Main tools
        SectionHeading("CREATE & MANAGE", "Your everyday workspaces")
        WorkspaceAction("Content Library", "Preview • copy • download • manual share", Icons.Default.Share, onNavigateToQueue)
        WorkspaceAction("Reel Studio", "Make a vertical Reel from your video clips", Icons.Default.Movie, onNavigateToReels)
        WorkspaceAction("Trend Research", "Explore opportunities and topic ideas", Icons.Default.Search, onNavigateToOpportunities)

        // Account / publishing setup
        Card(
            modifier = Modifier.fillMaxWidth().testTag("dashboard_status_badge"),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White)
        ) {
            Column(Modifier.padding(17.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color(0xFFFFF1DC), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(40.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CloudOff, contentDescription = null, tint = Color(0xFFB66A18))
                        }
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Social account connections", color = Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Connect only when you want publishing integrations", color = Muted, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "Accounts are not assumed to be connected. Public posts remain behind your approval; live trend research and analytics need their own integrations.",
                    color = Muted, fontSize = 11.sp, lineHeight = 17.sp
                )
                Spacer(Modifier.height(13.dp))
                OutlinedButton(
                    onClick = onNavigateToMetaConnection,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Manage connections")
                }
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

private data class AgentInfo(
    val number: String,
    val name: String,
    val task: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

@Composable
private fun AgentCardRow(first: AgentInfo, second: AgentInfo, isRunning: Boolean, hasRun: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        AgentMiniCard(first, isRunning, hasRun, Modifier.weight(1f))
        AgentMiniCard(second, isRunning, hasRun, Modifier.weight(1f))
    }
}

@Composable
private fun AgentMiniCard(agent: AgentInfo, isRunning: Boolean, hasRun: Boolean, modifier: Modifier = Modifier) {
    val status = if (isRunning) "IN WORKFLOW" else if (hasRun) "RUN RECORDED" else "NOT RUN YET"
    val statusColor = if (isRunning) Color(0xFF16845B) else if (hasRun) Violet else Muted
    Card(modifier = modifier, shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = Color.White), elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)) {
        Column(Modifier.fillMaxWidth().padding(13.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(agent.number, color = Violet, fontSize = 10.sp, fontWeight = FontWeight.Black)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(8.dp).clip(CircleShape).background(statusColor))
            }
            Spacer(Modifier.height(9.dp))
            Surface(color = Color(0xFFF0EDFF), shape = RoundedCornerShape(13.dp), modifier = Modifier.size(40.dp)) {
                Box(contentAlignment = Alignment.Center) { Icon(agent.icon, contentDescription = null, tint = Violet, modifier = Modifier.size(22.dp)) }
            }
            Spacer(Modifier.height(10.dp))
            Text(agent.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Text(agent.task, color = Muted, fontSize = 10.sp, lineHeight = 14.sp, minLines = 2)
            Spacer(Modifier.height(10.dp))
            Surface(color = Color(0xFFF5F3FA), shape = RoundedCornerShape(8.dp)) {
                Text(status, color = statusColor, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
            }
        }
    }
}

@Composable
private fun MetricTile(
    title: String,
    value: String,
    note: String,
    tint: Color,
    modifier: Modifier = Modifier,
    index: String
) {
    Card(modifier = modifier, shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text(index, color = Violet, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
            }
            Text(value, color = Ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Surface(color = tint, shape = RoundedCornerShape(7.dp)) {
                Text(note, color = Ink, fontSize = 8.sp, modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp), maxLines = 1)
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.25.sp)
        Text(subtitle, color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun WorkspaceAction(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(color = Color(0xFFF0EDFF), shape = RoundedCornerShape(12.dp), modifier = Modifier.size(42.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = Violet, modifier = Modifier.size(21.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = Muted, fontSize = 10.sp)
            }
            Text("OPEN  ›", color = Violet, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}
