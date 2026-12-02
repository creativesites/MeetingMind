package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.craftflowtechnologies.meetingmind.core.work.XRayCluster
import com.craftflowtechnologies.meetingmind.core.work.XRayGraph
import com.craftflowtechnologies.meetingmind.core.work.XRayNode
import com.craftflowtechnologies.meetingmind.core.work.XRayNodeType
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue


@Composable
fun XRayView(
    graph: XRayGraph,
    modifier: Modifier = Modifier
) {
    var selectedNode by remember { mutableStateOf<XRayNode?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MM.space.l, vertical = MM.space.s),
        verticalArrangement = Arrangement.spacedBy(MM.space.l)
    ) {
        // Summary Masthead
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MM.radius.small)
                .background(MM.colors.accentWash)
                .border(MMSize.hairline, MM.colors.accent.copy(alpha = 0.25f), MM.radius.small)
                .padding(MM.space.l)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MM.space.s)
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MM.colors.accent,
                        modifier = Modifier.size(MMSize.iconSmall)
                    )
                    Text(
                        text = "Professional X-Ray",
                        style = MM.type.caption,
                        color = MM.colors.accent
                    )
                }

                Text(
                    text = graph.summary,
                    style = MM.type.secondary,
                    color = MM.colors.ink
                )

                if (graph.citedQuotes.isNotEmpty()) {
                    Text(
                        text = "${graph.citedQuotes.size} cited ${if (graph.citedQuotes.size == 1) "source quote" else "source quotes"} in context pack",
                        style = MM.type.caption,
                        color = MM.colors.inkSecondary
                    )
                }
            }
        }

        // Entity Clusters
        graph.clusters.forEach { cluster ->
            ClusterSection(
                cluster = cluster,
                onNodeClick = { selectedNode = it }
            )
        }
    }

    selectedNode?.let { node ->
        AlertDialog(
            onDismissRequest = { selectedNode = null },
            containerColor = MM.colors.surfaceRaised,
            title = {
                Text(
                    text = node.title,
                    style = MM.type.heading,
                    color = MM.colors.ink
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                    node.subtitle?.let {
                        Text(text = it, style = MM.type.secondary, color = MM.colors.inkSecondary)
                    }
                    node.citationQuote?.let { quote ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MM.radius.small)
                                .background(MM.colors.surfaceSunk)
                                .border(MMSize.hairline, MM.colors.lineFaint, MM.radius.small)
                                .padding(MM.space.s)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                                Icon(
                                    imageVector = Icons.Default.FormatQuote,
                                    contentDescription = null,
                                    tint = MM.colors.accent,
                                    modifier = Modifier.size(MMSize.iconSmall)
                                )
                                Text(
                                    text = "\"$quote\"",
                                    style = MM.type.caption,
                                    color = MM.colors.ink
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedNode = null }) {
                    Text("Close", style = MM.type.bodyStrong, color = MM.colors.accent)
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClusterSection(
    cluster: XRayCluster,
    onNodeClick: (XRayNode) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        WorkSectionTitle(cluster.label, cluster.nodes.size.toString(), top = MM.space.xs)

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MM.space.s),
            verticalArrangement = Arrangement.spacedBy(MM.space.s)
        ) {
            cluster.nodes.forEach { node ->
                XRayNodeChip(node = node, onClick = { onNodeClick(node) })
            }
        }
    }
}

@Composable
private fun XRayNodeChip(
    node: XRayNode,
    onClick: () -> Unit
) {
    val chipBorderColor = when (node.type) {
        XRayNodeType.DECISION -> MM.colors.accent.copy(alpha = 0.45f)
        XRayNodeType.RISK -> MM.colors.danger.copy(alpha = 0.45f)
        else -> MM.colors.lineSoft
    }

    Box(
        modifier = Modifier
            .heightIn(min = MMSize.minTouch)
            .clip(MM.radius.small)
            .background(MM.colors.surfaceRaised)
            .border(MMSize.hairline, chipBorderColor, MM.radius.small)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = MM.space.s, vertical = MM.space.xs)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MM.space.xs)
            ) {
                Text(
                    text = node.title,
                    style = MM.type.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = MM.colors.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (node.citationQuote != null) {
                    Icon(
                        imageVector = Icons.Default.FormatQuote,
                        contentDescription = "Cited quote",
                        tint = MM.colors.accent,
                        modifier = Modifier.size(MMSize.iconSmall)
                    )
                }
            }
            node.subtitle?.let {
                Text(
                    text = it,
                    style = MM.type.caption,
                    color = MM.colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
