package com.vfxcreator.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val StudioBackground = Color(0xFF090B12)
private val StudioSurface = Color(0xFF151A27)
private val StudioAccent = Color(0xFF8B5CF6)
private val StudioText = Color(0xFFF4F2FF)
private val StudioMuted = Color(0xFFA7A4B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VfxStudioTheme {
                VfxCreatorHome()
            }
        }
    }
}

@Composable
private fun VfxStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = StudioAccent,
            secondary = Color(0xFF22D3EE),
            background = StudioBackground,
            surface = StudioSurface,
            onPrimary = Color.White,
            onBackground = StudioText,
            onSurface = StudioText
        ),
        content = content
    )
}

private data class StudioProject(
    val name: String,
    val description: String
)

private data class Workspace(
    val name: String,
    val description: String,
    val status: String
)

@Composable
private fun VfxCreatorHome() {
    val projects = remember { mutableStateListOf<StudioProject>() }
    var selectedWorkspace by remember { mutableStateOf("Home Studio") }
    var message by remember { mutableStateOf("Your creative workspace is ready.") }

    val workspaces = listOf(
        Workspace("Video Editor", "Timeline, clips, layers and transitions", "PLANNED"),
        Workspace("Advanced VFX", "Masks, chroma key and compositing", "PLANNED"),
        Workspace("3D & CGI", "Models, materials, lighting and animation", "PLANNED"),
        Workspace("Motion Graphics", "Animated text, shapes and keyframes", "PLANNED"),
        Workspace("Audio Studio", "Multitrack audio and sound design", "PLANNED"),
        Workspace("Color Grading", "Color wheels, curves and LUT workflow", "PLANNED"),
        Workspace("AI Creative Tools", "Captions and assisted editing", "PLANNED"),
        Workspace("Export Center", "Render settings and output management", "PLANNED")
    )

    Scaffold(
        containerColor = StudioBackground
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "VFX CREATOR STUDIO",
                        color = StudioText,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "CREATE  •  EDIT  •  ANIMATE  •  TRANSFORM",
                        color = StudioMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = StudioSurface),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Your mobile creative studio",
                            color = StudioText,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "A native Android foundation for professional video editing, VFX, motion graphics and 3D creation.",
                            color = StudioMuted,
                            fontSize = 14.sp,
                            lineHeight = 21.sp
                        )
                        Button(
                            onClick = {
                                val number = projects.size + 1
                                projects.add(
                                    StudioProject(
                                        name = "Untitled Project $number",
                                        description = "New project • Not yet edited"
                                    )
                                )
                                message = "Project created successfully."
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StudioAccent),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("＋  Create New Project", fontWeight = FontWeight.Bold)
                        }
                        Text(text = message, color = Color(0xFFB9A5FF), fontSize = 12.sp)
                    }
                }
            }

            item {
                SectionHeading(title = "PROJECTS", subtitle = "${projects.size} projects")
            }

            if (projects.isEmpty()) {
                item {
                    EmptyProjectCard()
                }
            } else {
                items(projects) { project ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioSurface),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(project.name, color = StudioText, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(project.description, color = StudioMuted, fontSize = 12.sp)
                        }
                    }
                }
            }

            item {
                SectionHeading(title = "CREATIVE WORKSPACES", subtitle = "Choose a workspace")
            }

            items(workspaces) { workspace ->
                WorkspaceCard(
                    workspace = workspace,
                    selected = selectedWorkspace == workspace.name,
                    onClick = {
                        selectedWorkspace = workspace.name
                        message = "${workspace.name} selected. Its editing tools will be added in upcoming development phases."
                    }
                )
            }

            item {
                Surface(
                    color = Color(0xFF101522),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(Color(0xFF34D399), RoundedCornerShape(50))
                        )
                        Text(
                            text = "  FOUNDATION BUILD  •  v0.1.0",
                            color = StudioMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(title, color = StudioText, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = StudioMuted, fontSize = 11.sp)
    }
}

@Composable
private fun EmptyProjectCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF101522)),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No projects yet", color = StudioText, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Create your first project to get started.",
                color = StudioMuted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun WorkspaceCard(
    workspace: Workspace,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) Color(0xFF292044) else StudioSurface
        ),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    workspace.name,
                    color = StudioText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                Text(
                    workspace.description,
                    color = StudioMuted,
                    fontSize = 12.sp
                )
            }
            Text(
                workspace.status,
                color = Color(0xFFB9A5FF),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
