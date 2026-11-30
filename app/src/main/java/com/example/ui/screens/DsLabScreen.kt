package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ds.CourseAlgorithms
import com.example.data.ds.SortField
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkySurface
import com.example.ui.viewmodel.CourseHubUiState

@Composable
fun DsLabScreen(
    uiState: CourseHubUiState,
    onBinarySearchCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val snapshot = uiState.dsSnapshot
    val stackItems = remember(snapshot.recentActivityStack) {
        snapshot.getRecentStackAsList().take(8)
    }
    val allWaitlists = remember(snapshot.waitlistQueues) {
        snapshot.waitlistQueues.values.flatten()
    }
    val quickSortBench = remember(uiState.allCourses, uiState.sortField) {
        CourseAlgorithms.quickSort(uiState.allCourses, uiState.sortField)
    }
    val mergeSortBench = remember(uiState.allCourses, uiState.sortField) {
        CourseAlgorithms.mergeSort(uiState.allCourses, uiState.sortField)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("ds_lab_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = RoyalBlue)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Data Structures Live Lab",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = "Inspect the live Lists, Dictionaries, Sets, FIFO Queues, LIFO Stack, and Search/Sort algorithms powering CourseHub.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                    )
                }
            }
        }

        // 1. Binary Search Interactive Tracer
        item {
            DsSectionCard(
                title = "Searching: Binary Search O(log n) vs Linear Search O(n)",
                icon = Icons.Filled.Search,
                badge = "${uiState.allCourses.size} items"
            ) {
                OutlinedTextField(
                    value = uiState.binarySearchQuery,
                    onValueChange = onBinarySearchCodeChange,
                    label = { Text("Enter exact course code (e.g. CS201, WEB305)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ds_binary_search_input")
                )
                Spacer(modifier = Modifier.height(8.dp))
                val res = uiState.binarySearchResult
                if (res != null) {
                    Surface(
                        color = SkySurface,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${res.algorithmName} · ${res.comparisons} comparison(s)",
                                style = MaterialTheme.typography.labelLarge,
                                color = RoyalBlue
                            )
                            res.traceSteps.forEach { step ->
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFamily
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Tip: Type a course code above to watch Binary Search divide the sorted course List in half on each step.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 2. Sorting Algorithms Benchmark
        item {
            DsSectionCard(
                title = "Sorting: Quick Sort vs Merge Sort",
                icon = Icons.Filled.Code,
                badge = uiState.sortField.label
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = SkySurface,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Quick Sort", style = MaterialTheme.typography.titleSmall, color = RoyalBlue)
                            Text(
                                text = "${quickSortBench.comparisons} comparisons\n${quickSortBench.operations} swaps",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        color = SkySurface,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Merge Sort", style = MaterialTheme.typography.titleSmall, color = RoyalBlue)
                            Text(
                                text = "${mergeSortBench.comparisons} comparisons\n${mergeSortBench.operations} merges",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily
                            )
                        }
                    }
                }
            }
        }

        // 3. List (Course Catalog)
        item {
            DsSectionCard(
                title = "List — Course Catalogue",
                icon = Icons.Filled.List,
                badge = "size = ${snapshot.courseCatalogList.size}"
            ) {
                snapshot.courseCatalogList.take(6).forEachIndexed { index, course ->
                    Text(
                        text = "[$index] ${course.code} -> ${course.title} (${course.enrolledCount}/${course.capacity})",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
                if (snapshot.courseCatalogList.size > 6) {
                    Text(
                        text = "... +${snapshot.courseCatalogList.size - 6} more elements",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 4. Dictionary / HashMap
        item {
            DsSectionCard(
                title = "Dictionary (HashMap) — O(1) Record Lookup",
                icon = Icons.Filled.DataObject,
                badge = "${snapshot.courseDictionary.size} courses · ${snapshot.studentDictionary.size} users"
            ) {
                Text(
                    text = "courseDictionary[id] -> CourseRecord",
                    style = MaterialTheme.typography.labelMedium,
                    color = RoyalBlue
                )
                snapshot.courseDictionary.entries.take(4).forEach { (id, course) ->
                    Text(
                        text = "  $id: { code: \"${course.code}\", seatsLeft: ${course.availableSeats} }",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily
                    )
                }
            }
        }

        // 5. Set (Duplicate Prevention)
        item {
            DsSectionCard(
                title = "Set (HashSet) — Duplicate Enrollment Guard",
                icon = Icons.Filled.VerifiedUser,
                badge = "${snapshot.activeEnrollmentKeys.size} unique keys"
            ) {
                if (snapshot.activeEnrollmentKeys.isEmpty()) {
                    Text(
                        text = "Set is empty: {} — enroll in any course to insert \"studentId:courseId\" into the Set.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = snapshot.activeEnrollmentKeys.joinToString(prefix = "{ ", postfix = " }"),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFamily,
                        color = EmeraldSuccess
                    )
                }
            }
        }

        // 6. Queue (FIFO Waiting Lists)
        item {
            DsSectionCard(
                title = "Queue (FIFO) — Course Waiting Lists",
                icon = Icons.Filled.Queue,
                badge = "${allWaitlists.size} waiting"
            ) {
                if (allWaitlists.isEmpty()) {
                    Text(
                        text = "All waiting list queues are empty. Enroll in a full course (like CS299 after its 1 seat is taken) to observe FIFO enqueue/dequeue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    allWaitlists.forEachIndexed { idx, node ->
                        Surface(
                            color = AmberContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            Text(
                                text = "${if (idx == 0) "FRONT -> " else ""}#${node.position} [${node.courseCode}] ${node.studentName}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFamily,
                                color = AmberWarning,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }

        // 7. Stack (LIFO Activity Log)
        item {
            DsSectionCard(
                title = "Stack (LIFO) — Recent Registration Activity",
                icon = Icons.Filled.Layers,
                badge = "${snapshot.recentActivityStack.size} frames"
            ) {
                if (stackItems.isEmpty()) {
                    Text(
                        text = "Stack is empty. Register or enroll to push frames onto the activity stack.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    stackItems.forEachIndexed { idx, frame ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (idx == 0) EmeraldContainer else SkyContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = if (idx == 0) "TOP" else "[-$idx]",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (idx == 0) EmeraldSuccess else RoyalBlue,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${frame.action}: ${frame.details}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        if (idx < stackItems.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DsSectionCard(
    title: String,
    icon: ImageVector,
    badge: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = RoyalBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(
                    color = SkyContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalBlue,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            content()
        }
    }
}
