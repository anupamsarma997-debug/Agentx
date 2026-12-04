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
