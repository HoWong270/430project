package com.example.a430project

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.Serializable

import android.R
import com.example.a430project.R as AppR


import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.text.SimpleDateFormat
import android.app.DatePickerDialog
import androidx.recyclerview.widget.GridLayoutManager


class MainActivity : AppCompatActivity() {


    private val taskList: MutableList<Task> by lazy { loadTasks() }
    private lateinit var adapter: TaskAdapter
    private val TASK_PREFS = "task_prefs"
    private val TASK_LIST_KEY = "task_list"


    private val MILLIS_IN_DAY = 24 * 60 * 60 * 1000L
    private val URGENT_THRESHOLD = 1 * MILLIS_IN_DAY


    private val editTaskLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val data: Intent? = result.data


            if (data?.getBooleanExtra(TaskDetailActivity.RESULT_DELETE, false) == true) {
                val taskToDelete = data.getSerializableExtra(TaskDetailActivity.EXTRA_TASK) as Task
                taskList.remove(taskToDelete)
            }
            else if (data?.hasExtra(TaskDetailActivity.RESULT_TASK) == true) {
                val updatedTask = data.getSerializableExtra(TaskDetailActivity.RESULT_TASK) as Task

                val index = taskList.indexOfFirst { it.id == updatedTask.id }
                if (index != -1) {
                    taskList[index] = updatedTask
                }
            }
            sortTasks()
            saveTasks()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(AppR.layout.activity_main)

        val recyclerView: RecyclerView = findViewById(AppR.id.recyclerView)

        adapter = TaskAdapter(
            taskList,
            {
                saveTasks()
                sortTasks()
            },
            ::launchDetailActivity
        )

        recyclerView.adapter = adapter
        recyclerView.layoutManager = LinearLayoutManager(this)

        sortTasks()

        findViewById<Button>(AppR.id.addTaskButton).setOnClickListener {
            showAddTaskDialog()
        }

        findViewById<Button>(AppR.id.viewCalendarButton).setOnClickListener {

            val intent = Intent(this, CalendarActivity::class.java)
            startActivity(intent)
        }
    }


    private fun sortTasks() {
        taskList.sortWith(compareBy<Task> { it.isCompleted }
            .thenBy { it.priority }
            .thenByDescending { it.id })
        adapter.notifyDataSetChanged()
    }


    private fun showAddTaskDialog() {
        val titleInput = EditText(this)
        titleInput.setSingleLine(true)
        titleInput.hint = "Enter task title"

        AlertDialog.Builder(this)
            .setTitle("Add New Task")
            .setView(titleInput)
            .setPositiveButton("Next") { dialog, _ ->
                val taskTitle = titleInput.text.toString().trim()
                if (taskTitle.isNotEmpty()) {
                    showPrioritySelectionDialog(taskTitle)
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.cancel()
            }
            .show()
    }

    private fun showPrioritySelectionDialog(taskTitle: String) {
        val priorities = arrayOf("1 - High Priority", "2 - Medium Priority", "3 - Low Priority (Default)")
        var selectedPriorityIndex = 2

        AlertDialog.Builder(this)
            .setTitle("Select Task Priority")
            .setSingleChoiceItems(priorities, selectedPriorityIndex) { _, index ->
                selectedPriorityIndex = index
            }
            .setPositiveButton("Add Task") { dialog, _ ->
                val taskPriority = selectedPriorityIndex + 1
                addNewTask(taskTitle, taskPriority)
                dialog.dismiss()
            }
            .setNegativeButton("Back") { dialog, _ ->
                dialog.cancel()
            }
            .show()
    }

    private fun addNewTask(title: String, priority: Int) {
        val newTask = Task(title, priority = priority)
        taskList.add(0, newTask)

        sortTasks()
        saveTasks()
    }


    private fun launchDetailActivity(taskToEdit: Task) {
        val intent = Intent(this, TaskDetailActivity::class.java)
        intent.putExtra(TaskDetailActivity.EXTRA_TASK, taskToEdit)
        editTaskLauncher.launch(intent)
    }

    private fun saveTasks() {
        val prefs = getSharedPreferences(TASK_PREFS, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val json = Gson().toJson(taskList)
        editor.putString(TASK_LIST_KEY, json)
        editor.apply()
    }

    private fun loadTasks(): MutableList<Task> {
        val prefs = getSharedPreferences(TASK_PREFS, Context.MODE_PRIVATE)
        val json = prefs.getString(TASK_LIST_KEY, null)

        if (json == null) {
            return mutableListOf()
        }

        val type = object : TypeToken<MutableList<Task>>() {}.type
        return Gson().fromJson(json, type) ?: mutableListOf()
    }


    data class Subtask(
        var name: String,
        var isCompleted: Boolean = false,
        val id: Long = System.currentTimeMillis()
    ) : Serializable

    data class Task(
        var title: String,
        var isCompleted: Boolean = false,
        val id: Long = System.currentTimeMillis(),
        var priority: Int = 3,
        var notes: String = "",
        var dueDate: Long? = null,
        var subtasksJson: String = ""
    ) : Serializable


    inner class TaskAdapter(
        private val tasks: MutableList<Task>,
        private val onTaskModified: () -> Unit,
        private val onTaskEdit: (Task) -> Unit
    ) : RecyclerView.Adapter<TaskAdapter.TaskViewHolder>() {

        inner class TaskViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val titleTextView: TextView = itemView.findViewById(AppR.id.task_title)
            val completeCheckBox: CheckBox = itemView.findViewById(AppR.id.task_checkbox)
            val priorityTextView: TextView = itemView.findViewById(AppR.id.priorityTextView)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(AppR.layout.item_task, parent, false)
            return TaskViewHolder(view)
        }

        private fun getSubtaskList(json: String?): List<Subtask> {
            if (json.isNullOrEmpty()) return emptyList()

            val type = object : TypeToken<List<Subtask>>() {}.type
            return Gson().fromJson(json, type) ?: emptyList()
        }

        override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
            val currentTask = tasks[position]
            holder.titleTextView.text = currentTask.title
            holder.completeCheckBox.isChecked = currentTask.isCompleted


            var isUrgent = false
            var isOverdue = false
            val currentTime = System.currentTimeMillis()

            if (currentTask.dueDate != null && !currentTask.isCompleted) {
                val timeDifference = currentTask.dueDate!! - currentTime

                if (timeDifference < 0) {
                    isOverdue = true
                } else if (timeDifference <= URGENT_THRESHOLD) {
                    isUrgent = true
                }
            }


            val backgroundColor = holder.itemView.context.getColor(
                when {
                    currentTask.isCompleted -> AppR.color.color_completed
                    isOverdue -> AppR.color.color_overdue
                    isUrgent -> AppR.color.color_urgent
                    else -> android.R.color.white
                }
            )
            holder.itemView.setBackgroundColor(backgroundColor)



            holder.priorityTextView.text = when (currentTask.priority) {
                1 -> "HIGH"
                2 -> "MED"
                else -> "LOW"
            }

            holder.priorityTextView.setTextColor(
                when {

                    isOverdue || isUrgent -> holder.itemView.context.getColor(AppR.color.black)

                    currentTask.priority == 1 -> holder.itemView.context.getColor(android.R.color.holo_red_dark)
                    currentTask.priority == 2 -> holder.itemView.context.getColor(AppR.color.accent_orange)
                    else -> holder.itemView.context.getColor(AppR.color.dark_gray)
                }
            )


            val subtaskTextView: TextView = holder.itemView.findViewById(AppR.id.subtaskProgressTextView)

            val subtasks = getSubtaskList(currentTask.subtasksJson)
            val totalSubtasks = subtasks.size

            if (totalSubtasks > 0) {
                val completedSubtasks = subtasks.count { it.isCompleted }

                subtaskTextView.text = "Checklist: $completedSubtasks/$totalSubtasks Done"
                subtaskTextView.visibility = View.VISIBLE
            } else {
                subtaskTextView.visibility = View.GONE
            }



            holder.itemView.setOnClickListener {
                onTaskEdit(currentTask)
            }

            holder.completeCheckBox.setOnCheckedChangeListener { _, isChecked ->
                currentTask.isCompleted = isChecked
                onTaskModified()
            }


            holder.itemView.setOnLongClickListener {
                AlertDialog.Builder(holder.itemView.context)
                    .setTitle("Confirm Deletion")
                    .setMessage("Are you sure you want to delete this task?")
                    .setPositiveButton("Delete") { _, _ ->
                        tasks.removeAt(position)
                        notifyItemRemoved(position)
                        onTaskModified()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
                true
            }
        }

        override fun getItemCount() = tasks.size
    }


    class TaskDetailActivity : AppCompatActivity() {

        private lateinit var originalTask: Task
        private lateinit var dueDateTextView: TextView
        private lateinit var subtaskContainer: LinearLayout
        private lateinit var currentSubtasks: MutableList<Subtask>

        companion object {
            const val EXTRA_TASK = "task_extra"
            const val RESULT_TASK = "task_result"
            const val RESULT_DELETE = "delete_result"
        }

        private fun subtaskListToJson(subtasks: List<Subtask>): String {
            return Gson().toJson(subtasks)
        }

        private fun jsonToSubtaskList(json: String?): MutableList<Subtask> {
            if (json.isNullOrEmpty()) return mutableListOf()
            val type = object : TypeToken<MutableList<Subtask>>() {}.type
            return Gson().fromJson(json, type) ?: mutableListOf()
        }

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(AppR.layout.activity_task_detail)

            originalTask = intent.getSerializableExtra(EXTRA_TASK) as Task

            val titleEditText: EditText = findViewById(AppR.id.detailTitleEditText)
            val notesEditText: EditText = findViewById(AppR.id.detailNotesEditText)
            val prioritySpinner: Spinner = findViewById(AppR.id.detailPrioritySpinner)
            val deleteButton: Button = findViewById(AppR.id.detailDeleteButton)
            dueDateTextView = findViewById(AppR.id.detailDueDateTextView)
            val setDateButton: Button = findViewById(AppR.id.detailSetDateButton)

            subtaskContainer = findViewById(AppR.id.subtaskContainer)
            val addSubtaskButton: Button = findViewById(AppR.id.addSubtaskButton)

            titleEditText.setText(originalTask.title)
            notesEditText.setText(originalTask.notes)
            prioritySpinner.setSelection(originalTask.priority - 1)
            updateDueDateText(originalTask.dueDate)

            currentSubtasks = jsonToSubtaskList(originalTask.subtasksJson)
            renderSubtasks()

            setDateButton.setOnClickListener {
                showDatePicker()
            }

            addSubtaskButton.setOnClickListener {
                addNewSubtask()
            }

            deleteButton.setOnClickListener {
                val resultIntent = Intent()
                    .putExtra(RESULT_DELETE, true)
                    .putExtra(EXTRA_TASK, originalTask)
                setResult(Activity.RESULT_OK, resultIntent)
                finish()
            }
        }

        private fun updateDueDateText(timestamp: Long?) {
            if (timestamp == null) {
                dueDateTextView.text = getString(AppR.string.no_date_set)
            } else {
                val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
                dueDateTextView.text = dateFormat.format(Date(timestamp))
            }
        }

        private fun showDatePicker() {
            val calendar = Calendar.getInstance()
            if (originalTask.dueDate != null) {
                calendar.timeInMillis = originalTask.dueDate!!
            }

            val dialog = DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
                calendar.set(selectedYear, selectedMonth, selectedDay, 0, 0, 0)
                originalTask.dueDate = calendar.timeInMillis
                updateDueDateText(originalTask.dueDate)
            }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH))
            dialog.show()
        }

        private fun renderSubtasks() {
            subtaskContainer.removeAllViews()
            currentSubtasks.forEach { subtask ->
                subtaskContainer.addView(createSubtaskView(subtask))
            }
        }

        private fun createSubtaskView(subtask: Subtask): View {
            val context = this
            val layout = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }

            val checkBox = CheckBox(context).apply {
                isChecked = subtask.isCompleted
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                setOnCheckedChangeListener { _, isChecked ->
                    subtask.isCompleted = isChecked
                }
            }

            val editText = EditText(context).apply {
                setText(subtask.name)
                hint = "Subtask name"
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1.0f
                )
            }
            editText.tag = subtask.id

            layout.addView(checkBox)
            layout.addView(editText)
            return layout
        }

        private fun addNewSubtask() {
            val newSubtask = Subtask(name = "")
            currentSubtasks.add(newSubtask)
            renderSubtasks()
        }

        override fun finish() {
            if (isFinishing) return


            val updatedSubtasks = mutableListOf<Subtask>()
            for (i in 0 until subtaskContainer.childCount) {
                val row = subtaskContainer.getChildAt(i) as LinearLayout
                val checkBox = row.getChildAt(0) as CheckBox
                val editText = row.getChildAt(1) as EditText

                val originalSubtask = currentSubtasks.find { it.id == editText.tag as Long }

                if (editText.text.toString().trim().isNotEmpty()) {
                    updatedSubtasks.add(
                        Subtask(
                            name = editText.text.toString().trim(),
                            isCompleted = checkBox.isChecked,
                            id = originalSubtask?.id ?: System.currentTimeMillis()
                        )
                    )
                }
            }


            val updatedSubtasksJson = subtaskListToJson(updatedSubtasks)


            val titleEditText: EditText = findViewById(AppR.id.detailTitleEditText)
            val notesEditText: EditText = findViewById(AppR.id.detailNotesEditText)
            val prioritySpinner: Spinner = findViewById(AppR.id.detailPrioritySpinner)


            val updatedTask = originalTask.copy(
                title = titleEditText.text.toString(),
                notes = notesEditText.text.toString(),
                priority = prioritySpinner.selectedItemPosition + 1,
                dueDate = originalTask.dueDate,
                subtasksJson = updatedSubtasksJson
            )

            val resultIntent = Intent().putExtra(RESULT_TASK, updatedTask)
            setResult(Activity.RESULT_OK, resultIntent)

            super.finish()
        }
    }



    class CalendarActivity : AppCompatActivity() {

        private lateinit var calendarRecyclerView: RecyclerView
        private val calendar = Calendar.getInstance(Locale.getDefault())
        private lateinit var tasksDueMap: Map<Int, Int>

        private val TASK_PREFS = "task_prefs"
        private val TASK_LIST_KEY = "task_list"

        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(AppR.layout.activity_calendar)

            val monthFormat = java.text.SimpleDateFormat("MMMM yyyy", Locale.getDefault())
            findViewById<TextView>(AppR.id.monthTitleTextView).text = monthFormat.format(calendar.time)

            calendarRecyclerView = findViewById(AppR.id.calendarRecyclerView)
            calendarRecyclerView.layoutManager = GridLayoutManager(this, 7)

            loadAndPrepareCalendarData()
        }

        private fun loadTasks(): List<Task> {
            val prefs = getSharedPreferences(TASK_PREFS, Context.MODE_PRIVATE)
            val json = prefs.getString(TASK_LIST_KEY, null)

            if (json == null) {
                return emptyList()
            }

            val type = object : TypeToken<List<Task>>() {}.type
            return Gson().fromJson(json, type) ?: emptyList()
        }

        private fun loadAndPrepareCalendarData() {
            val allTasks = loadTasks()

            tasksDueMap = calculateTasksDuePerDay(allTasks)

            val daysInMonth = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)

            val startDayCalendar = calendar.clone() as Calendar
            startDayCalendar.set(Calendar.DAY_OF_MONTH, 1)

            val startDayOfWeek = startDayCalendar.get(Calendar.DAY_OF_WEEK)
            val daysList = mutableListOf<CalendarDay>()

            val offset = startDayOfWeek - 1
            for (i in 0 until offset) {
                daysList.add(CalendarDay(0, 0))
            }

            for (dayOfMonth in 1..daysInMonth) {
                val taskCount = tasksDueMap[dayOfMonth] ?: 0
                daysList.add(CalendarDay(dayOfMonth, taskCount))
            }

            calendarRecyclerView.adapter = CalendarAdapter(daysList, this)
        }

        private fun calculateTasksDuePerDay(tasks: List<Task>): Map<Int, Int> {
            val map = mutableMapOf<Int, Int>()

            val displayMonth = calendar.get(Calendar.MONTH)
            val displayYear = calendar.get(Calendar.YEAR)

            for (task in tasks) {
                if (task.dueDate != null && !task.isCompleted) {

                    val dueCalendar = Calendar.getInstance()
                    dueCalendar.timeInMillis = task.dueDate!!

                    if (dueCalendar.get(Calendar.MONTH) == displayMonth &&
                        dueCalendar.get(Calendar.YEAR) == displayYear) {

                        val dayOfMonth = dueCalendar.get(Calendar.DAY_OF_MONTH)
                        map[dayOfMonth] = (map[dayOfMonth] ?: 0) + 1
                    }
                }
            }
            return map
        }


        data class CalendarDay(
            val dayOfMonth: Int,
            val taskCount: Int
        )


        class CalendarAdapter(
            private val days: List<CalendarDay>,
            private val context: Context
        ) : RecyclerView.Adapter<CalendarAdapter.DayViewHolder>() {

            inner class DayViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
                val dayTextView: TextView = itemView.findViewById(AppR.id.dayTextView)
            }

            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DayViewHolder {
                val view = LayoutInflater.from(parent.context).inflate(AppR.layout.item_calendar_day, parent, false)
                return DayViewHolder(view)
            }

            override fun onBindViewHolder(holder: DayViewHolder, position: Int) {
                val day = days[position]

                if (day.dayOfMonth == 0) {
                    holder.dayTextView.text = ""
                    holder.itemView.setBackgroundColor(context.getColor(android.R.color.transparent))
                    holder.itemView.isClickable = false
                } else {
                    holder.dayTextView.text = day.dayOfMonth.toString()
                    holder.itemView.isClickable = true


                    val colorId = when (day.taskCount) {
                        0 -> AppR.color.heatmap_safe
                        1 -> AppR.color.heatmap_low
                        2 -> AppR.color.heatmap_med
                        3, 4 -> AppR.color.heatmap_high
                        else -> AppR.color.heatmap_critical
                    }
                    holder.itemView.setBackgroundColor(context.getColor(colorId))

                    holder.dayTextView.setTextColor(context.getColor(AppR.color.black))
                }
            }

            override fun getItemCount() = days.size
        }
    }
}