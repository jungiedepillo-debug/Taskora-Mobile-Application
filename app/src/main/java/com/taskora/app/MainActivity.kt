
package com.taskora.app

import android.os.Bundle
import android.content.Context
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import org.json.JSONArray
import org.json.JSONObject

import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private val Background = Color(0xFF0D0D14)
private val SurfaceDark = Color(0xFF191925)
private val Purple = Color(0xFF9875FF)
private val Muted = Color(0xFF9996AA)
private val White = Color(0xFFF5F3FF)
private val HighColor = Color(0xFFFF6B7A)
private val MediumColor = Color(0xFFFFC857)
private val LowColor = Color(0xFF55D6A2)

private fun todayDate(): String = LocalDate.now().toString()

private fun formatDate(date: String): String = try {
    LocalDate.parse(date).format(
        DateTimeFormatter.ofPattern("MMMM d, yyyy", Locale.getDefault())
    )
} catch (e: Exception) {
    date
}

private fun dateToMillis(date: String): Long = try {
    LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC)
        .toInstant().toEpochMilli()
} catch (e: Exception) {
    System.currentTimeMillis()
}

private fun millisToDate(millis: Long): String =
    Instant.ofEpochMilli(millis)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()
        .toString()

data class TaskItem(
    val title: String,
    val category: String,
    val time: String,
    val done: Boolean = false,
    val priority: String = "Medium",
    val date: String = todayDate()
)

private fun priorityColor(priority: String): Color = when (priority) {
    "High" -> HighColor
    "Low" -> LowColor
    else -> MediumColor
}

private fun taskTimeValue(time: String): Long = try {
    SimpleDateFormat("hh:mm a", Locale.US)
        .parse(time.trim())?.time ?: Long.MAX_VALUE
} catch (e: Exception) {
    Long.MAX_VALUE
}

private fun isTaskOverdue(
    task: TaskItem,
    now: LocalDateTime
): Boolean {
    if (task.done || task.time.equals("No deadline", ignoreCase = true)) {
        return false
    }

    return try {
        val date = LocalDate.parse(task.date)
        val time = LocalTime.parse(
            task.time.trim(),
            DateTimeFormatter.ofPattern("hh:mm a", Locale.US)
        )

        LocalDateTime.of(date, time).isBefore(now)
    } catch (e: Exception) {
        false
    }
}

private fun saveTasks(context: Context, tasks: List<TaskItem>) {
    val array = JSONArray()

    tasks.forEach { task ->
        array.put(JSONObject().apply {
            put("title", task.title)
            put("category", task.category)
            put("time", task.time)
            put("done", task.done)
            put("priority", task.priority)
            put("date", task.date)
        })
    }

    context.getSharedPreferences(
        "TaskoraData",
        Context.MODE_PRIVATE
    ).edit().putString("tasks", array.toString()).apply()
}

private fun loadTasks(context: Context): List<TaskItem> {
    val saved = context.getSharedPreferences(
        "TaskoraData",
        Context.MODE_PRIVATE
    ).getString("tasks", null)

    if (saved == null) {
        return listOf(
            TaskItem("Finish CC104 Assignment", "School", "09:00 AM"),
            TaskItem("Prepare presentation", "School", "11:30 AM"),
            TaskItem("Review programming notes", "Study", "02:00 PM"),
            TaskItem("Organize project files", "Personal", "04:00 PM")
        )
    }

    return try {
        val array = JSONArray(saved)

        buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                add(
                    TaskItem(
                        title = item.getString("title"),
                        category = item.getString("category"),
                        time = item.getString("time"),
                        done = item.optBoolean("done", false),
                        priority = item.optString("priority", "Medium"),
                        date = item.optString("date", todayDate())
                            .ifBlank { todayDate() }
                    )
                )
            }
        }
    } catch (e: Exception) {
        emptyList()
    }
}

private fun sortEntries(
    entries: List<Pair<Int, TaskItem>>,
    option: String
): List<Pair<Int, TaskItem>> = when (option) {

    "High Priority First" -> entries.sortedBy {
        when (it.second.priority) {
            "High" -> 0
            "Medium" -> 1
            "Low" -> 2
            else -> 3
        }
    }

    "Low Priority First" -> entries.sortedBy {
        when (it.second.priority) {
            "Low" -> 0
            "Medium" -> 1
            "High" -> 2
            else -> 3
        }
    }

    "Deadline / Time" -> entries.sortedWith(
        compareBy(
            { it.second.date },
            { taskTimeValue(it.second.time) }
        )
    )

    "Pending First" -> entries.sortedBy {
        if (it.second.done) 1 else 0
    }

    "Newest First" -> entries.sortedByDescending {
        it.first
    }

    else -> entries
}
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            TaskoraApp()
        }
    }
}

@Composable
fun TaskoraTaskCard(
    task: TaskItem,
    onClick: () -> Unit,
    onToggleDone: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = SurfaceDark
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = task.done,
                    onCheckedChange = { onToggleDone() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = Purple,
                        uncheckedColor = Muted
                    )
                )

                Column(
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = task.title,
                        color = if (task.done) Muted else White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Text(
                        text = task.category,
                        color = Muted,
                        fontSize = 12.sp
                    )
                }

                Text(
                    text = task.priority,
                    color = priorityColor(task.priority),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${formatDate(task.date)} • ${task.time}",
                    color = Muted,
                    fontSize = 12.sp
                )

                TextButton(
                    onClick = onDelete
                ) {
                    Text(
                        text = "Delete",
                        color = HighColor
                    )
                }
            }
        }
    }
}

@Composable
fun TaskoraApp() {

    val context = androidx.compose.ui.platform.LocalContext.current

    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { }

    LaunchedEffect(Unit) {
        NotificationHelper.createNotificationChannel(context)

        if (
            Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }
    }

    val tasks = remember {
        mutableStateListOf<TaskItem>().apply {
            addAll(loadTasks(context))
        }
    }

    var selectedScreen by remember {
        mutableStateOf("Home")
    }

    var searchQuery by remember {
        mutableStateOf("")
    }

    var selectedCategory by remember {
        mutableStateOf("All")
    }

    var selectedSort by remember {
        mutableStateOf("Default")
    }

    var showAddTask by remember {
        mutableStateOf(false)
    }

    var showEditTask by remember {
        mutableStateOf(false)
    }

    var selectedTaskIndex by remember {
        mutableIntStateOf(-1)
    }

    var currentDate by remember {
        mutableStateOf(LocalDate.now())
    }

    var currentTime by remember {
        mutableStateOf(LocalDateTime.now())
    }

    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalDateTime.now()
            kotlinx.coroutines.delay(30_000)
        }
    }

    LaunchedEffect(tasks.toList()) {
        saveTasks(context, tasks)

        TaskReminderScheduler.scheduleTasks(
            context = context,
            tasks = tasks.toList()
        )
    }

    val categories = listOf(
        "All",
        "School",
        "Study",
        "Personal",
        "Work"
    )

    val filteredTasks = tasks
        .mapIndexed { index, task ->
            index to task
        }
        .filter { (_, task) ->
            val matchesSearch =
                task.title.contains(
                    searchQuery,
                    ignoreCase = true
                )

            val matchesCategory =
                selectedCategory == "All" ||
                        task.category == selectedCategory

            matchesSearch && matchesCategory
        }

    val sortedTasks = sortEntries(
        filteredTasks,
        selectedSort
    )

    val pendingTasks = sortedTasks.filter {
        !it.second.done
    }

    val completedTasks = sortedTasks.filter {
        it.second.done
    }

    val overdueTasks = tasks.mapIndexed { index, task ->
        index to task
    }.filter { (_, task) ->
        isTaskOverdue(task, currentTime)
    }

    val todayTasks = tasks.filter { task ->
        task.date == todayDate()
    }

    val completedCount = tasks.count {
        it.done
    }

    val pendingCount = tasks.count {
        !it.done
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "TASKORA",
                        color = Purple,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        text = when (selectedScreen) {
                            "Calendar" -> "Your Calendar"
                            "Tasks" -> "My Tasks"
                            else -> "Dashboard"
                        },
                        color = White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = LocalDate.now().format(
                        DateTimeFormatter.ofPattern(
                            "MMM d",
                            Locale.getDefault()
                        )
                    ),
                    color = Muted,
                    fontSize = 14.sp
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DashboardStat(
                    label = "Total",
                    count = tasks.size.toString(),
                    modifier = Modifier.weight(1f)
                )

                DashboardStat(
                    label = "Pending",
                    count = pendingCount.toString(),
                    modifier = Modifier.weight(1f)
                )

                DashboardStat(
                    label = "Completed",
                    count = completedCount.toString(),
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Home", "Tasks", "Calendar").forEach { screen ->
                    val isSelected = selectedScreen == screen

                    Button(
                        onClick = {
                            selectedScreen = screen
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSelected) {
                                Purple
                            } else {
                                SurfaceDark
                            },
                            contentColor = White
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(screen)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (selectedScreen) {

                "Home" -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Today's Overview",
                            color = White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "${todayTasks.size} tasks",
                            color = Muted,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (overdueTasks.isNotEmpty()) {
                        Text(
                            text = "Overdue",
                            color = HighColor,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        overdueTasks.forEach { (index, task) ->
                            TaskoraTaskCard(
                                task = task,
                                onClick = {
                                    selectedTaskIndex = index
                                    showEditTask = true
                                },
                                onToggleDone = {
                                    tasks[index] = task.copy(
                                        done = !task.done
                                    )
                                },
                                onDelete = {
                                    tasks.removeAt(index)
                                }
                            )

                            Spacer(modifier = Modifier.height(10.dp))
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    Text(
                        text = "Today's Tasks",
                        color = White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    if (todayTasks.isEmpty()) {
                        EmptyTaskMessage(
                            message = "No tasks scheduled for today."
                        )
                    } else {
                        todayTasks.forEach { task ->
                            val index = tasks.indexOf(task)

                            if (index >= 0) {
                                TaskoraTaskCard(
                                    task = task,
                                    onClick = {
                                        selectedTaskIndex = index
                                        showEditTask = true
                                    },
                                    onToggleDone = {
                                        tasks[index] = task.copy(
                                            done = !task.done
                                        )
                                    },
                                    onDelete = {
                                        tasks.removeAt(index)
                                    }
                                )

                                Spacer(
                                    modifier = Modifier.height(10.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            showAddTask = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Purple
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "+ Add New Task",
                            color = White
                        )
                    }
                }

                "Tasks" -> {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                        },
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            Text("Search tasks")
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = White,
                            unfocusedTextColor = White,
                            focusedBorderColor = Purple,
                            unfocusedBorderColor = Muted,
                            focusedLabelColor = Purple,
                            unfocusedLabelColor = Muted
                        )
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(
                                rememberScrollState()
                            ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        categories.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    selectedCategory = category
                                },
                                label = {
                                    Text(category)
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Purple,
                                    selectedLabelColor = White,
                                    labelColor = Muted
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    var sortMenuExpanded by remember {
                        mutableStateOf(false)
                    }

                    Box {
                        OutlinedButton(
                            onClick = {
                                sortMenuExpanded = true
                            }
                        ) {
                            Text(
                                text = "Sort: $selectedSort",
                                color = White
                            )
                        }

                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = {
                                sortMenuExpanded = false
                            }
                        ) {
                            listOf(
                                "Default",
                                "High Priority First",
                                "Low Priority First",
                                "Deadline / Time",
                                "Pending First",
                                "Newest First"
                            ).forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(option)
                                    },
                                    onClick = {
                                        selectedSort = option
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(
                                rememberScrollState()
                            ),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Pending Tasks (${pendingTasks.size})",
                            color = White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )

                        pendingTasks.forEach { (index, task) ->
                            TaskoraTaskCard(
                                task = task,
                                onClick = {
                                    selectedTaskIndex = index
                                    showEditTask = true
                                },
                                onToggleDone = {
                                    tasks[index] = task.copy(
                                        done = !task.done
                                    )
                                },
                                onDelete = {
                                    tasks.removeAt(index)
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "Completed Tasks (${completedTasks.size})",
                            color = White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )

                        completedTasks.forEach { (index, task) ->
                            TaskoraTaskCard(
                                task = task,
                                onClick = {
                                    selectedTaskIndex = index
                                    showEditTask = true
                                },
                                onToggleDone = {
                                    tasks[index] = task.copy(
                                        done = !task.done
                                    )
                                },
                                onDelete = {
                                    tasks.removeAt(index)
                                }
                            )
                        }

                        if (filteredTasks.isEmpty()) {
                            EmptyTaskMessage(
                                message = "No matching tasks found."
                            )
                        }
                    }

                    Button(
                        onClick = {
                            showAddTask = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Purple
                        )
                    ) {
                        Text("+ Add New Task")
                    }
                }

                "Calendar" -> {
                    CalendarScreen(
                        tasks = tasks,
                        selectedDate = currentDate,
                        onDateSelected = {
                            currentDate = it
                        },
                        onTaskClick = { task ->
                            val index = tasks.indexOf(task)

                            if (index >= 0) {
                                selectedTaskIndex = index
                                showEditTask = true
                            }
                        }
                    )
                }
            }
        }
    }

    if (showAddTask) {
        TaskEditorDialog(
            title = "Add New Task",
            initialTask = null,
            onDismiss = {
                showAddTask = false
            },
            onSave = { newTask ->
                tasks.add(newTask)
                showAddTask = false
            }
        )
    }

    if (showEditTask && selectedTaskIndex in tasks.indices) {
        TaskEditorDialog(
            title = "Edit Task",
            initialTask = tasks[selectedTaskIndex],
            onDismiss = {
                showEditTask = false
                selectedTaskIndex = -1
            },
            onSave = { updatedTask ->
                tasks[selectedTaskIndex] = updatedTask
                showEditTask = false
                selectedTaskIndex = -1
            }
        )
    }
}
@Composable
fun DashboardStat(
    label: String,
    count: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = SurfaceDark
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count,
                color = Purple,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = label,
                color = Muted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
fun EmptyTaskMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            color = Muted,
            textAlign = TextAlign.Center,
            fontSize = 14.sp
        )
    }
}

@Composable
fun CalendarScreen(
    tasks: List<TaskItem>,
    selectedDate: LocalDate,
    onDateSelected: (LocalDate) -> Unit,
    onTaskClick: (TaskItem) -> Unit
) {
    var displayedMonth by remember {
        mutableStateOf(YearMonth.now())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    displayedMonth = displayedMonth.minusMonths(1)
                }
            ) {
                Text("<", color = Purple, fontSize = 20.sp)
            }

            Text(
                text = displayedMonth.format(
                    DateTimeFormatter.ofPattern("MMMM yyyy")
                ),
                color = White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            TextButton(
                onClick = {
                    displayedMonth = displayedMonth.plusMonths(1)
                }
            ) {
                Text(">", color = Purple, fontSize = 20.sp)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            listOf("S", "M", "T", "W", "T", "F", "S").forEach {
                Text(
                    text = it,
                    color = Muted,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val firstDay = displayedMonth.atDay(1)
        val startingOffset = firstDay.dayOfWeek.value % 7
        val daysInMonth = displayedMonth.lengthOfMonth()
        val totalCells = ((startingOffset + daysInMonth + 6) / 7) * 7

        for (week in 0 until totalCells / 7) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                for (day in 0..6) {
                    val dayNumber = week * 7 + day - startingOffset + 1

                    if (dayNumber in 1..daysInMonth) {
                        val date = displayedMonth.atDay(dayNumber)
                        val hasTasks = tasks.any {
                            it.date == date.toString()
                        }
                        val isSelected = selectedDate == date

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(3.dp)
                                .aspectRatio(1f)
                                .background(
                                    color = if (isSelected) {
                                        Purple
                                    } else {
                                        SurfaceDark
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    onDateSelected(date)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = dayNumber.toString(),
                                    color = White,
                                    fontWeight = if (isSelected) {
                                        FontWeight.Bold
                                    } else {
                                        FontWeight.Normal
                                    }
                                )

                                if (hasTasks) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .background(
                                                color = if (isSelected) {
                                                    White
                                                } else {
                                                    Purple
                                                },
                                                shape = RoundedCornerShape(50)
                                            )
                                    )
                                }
                            }
                        }
                    } else {
                        Spacer(
                            modifier = Modifier
                                .weight(1f)
                                .padding(3.dp)
                                .aspectRatio(1f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = formatDate(selectedDate.toString()),
            color = White,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        val selectedTasks = tasks.filter {
            it.date == selectedDate.toString()
        }

        if (selectedTasks.isEmpty()) {
            EmptyTaskMessage("No tasks for this date.")
        } else {
            selectedTasks.forEach { task ->
                TaskoraTaskCard(
                    task = task,
                    onClick = {
                        onTaskClick(task)
                    },
                    onToggleDone = { },
                    onDelete = { }
                )

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
fun TaskEditorDialog(
    title: String,
    initialTask: TaskItem?,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit
) {
    var taskTitle by remember(initialTask) {
        mutableStateOf(initialTask?.title ?: "")
    }

    var category by remember(initialTask) {
        mutableStateOf(initialTask?.category ?: "School")
    }

    var taskTime by remember(initialTask) {
        mutableStateOf(initialTask?.time ?: "09:00 AM")
    }

    var priority by remember(initialTask) {
        mutableStateOf(initialTask?.priority ?: "Medium")
    }

    var taskDate by remember(initialTask) {
        mutableStateOf(
            initialTask?.date ?: todayDate()
        )
    }

    var categoryExpanded by remember {
        mutableStateOf(false)
    }

    var priorityExpanded by remember {
        mutableStateOf(false)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Text(
                text = title,
                color = White,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(
                    rememberScrollState()
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = taskTitle,
                    onValueChange = {
                        taskTitle = it
                    },
                    label = {
                        Text("Task title")
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = White,
                        unfocusedTextColor = White,
                        focusedBorderColor = Purple,
                        unfocusedBorderColor = Muted,
                        focusedLabelColor = Purple,
                        unfocusedLabelColor = Muted
                    )
                )

                Box {
                    OutlinedButton(
                        onClick = {
                            categoryExpanded = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Category: $category",
                            color = White
                        )
                    }

                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = {
                            categoryExpanded = false
                        }
                    ) {
                        listOf(
                            "School",
                            "Study",
                            "Personal",
                            "Work"
                        ).forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(option)
                                },
                                onClick = {
                                    category = option
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = taskDate,
                    onValueChange = {
                        taskDate = it
                    },
                    label = {
                        Text("Date (YYYY-MM-DD)")
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = White,
                        unfocusedTextColor = White,
                        focusedBorderColor = Purple,
                        unfocusedBorderColor = Muted,
                        focusedLabelColor = Purple,
                        unfocusedLabelColor = Muted
                    )
                )

                OutlinedTextField(
                    value = taskTime,
                    onValueChange = {
                        taskTime = it
                    },
                    label = {
                        Text("Time (e.g. 09:00 AM)")
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = White,
                        unfocusedTextColor = White,
                        focusedBorderColor = Purple,
                        unfocusedBorderColor = Muted,
                        focusedLabelColor = Purple,
                        unfocusedLabelColor = Muted
                    )
                )

                Box {
                    OutlinedButton(
                        onClick = {
                            priorityExpanded = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Priority: $priority",
                            color = White
                        )
                    }

                    DropdownMenu(
                        expanded = priorityExpanded,
                        onDismissRequest = {
                            priorityExpanded = false
                        }
                    ) {
                        listOf(
                            "High",
                            "Medium",
                            "Low"
                        ).forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(option)
                                },
                                onClick = {
                                    priority = option
                                    priorityExpanded = false
                                }
                            )
                        }
                    }
                }

                Text(
                    text = "Use the date format YYYY-MM-DD and time format HH:MM AM/PM.",
                    color = Muted,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (
                        taskTitle.isNotBlank() &&
                        runCatching {
                            LocalDate.parse(taskDate)
                            LocalTime.parse(
                                taskTime,
                                DateTimeFormatter.ofPattern(
                                    "hh:mm a",
                                    Locale.US
                                )
                            )
                        }.isSuccess
                    ) {
                        onSave(
                            TaskItem(
                                title = taskTitle.trim(),
                                category = category,
                                time = taskTime.trim(),
                                done = initialTask?.done ?: false,
                                priority = priority,
                                date = taskDate
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = Purple
                )
            ) {
                Text("Save", color = White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Muted)
            }
        }
    )
}
