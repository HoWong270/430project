//package com.example.a430project
//
//import android.view.LayoutInflater
//import android.view.View
//import android.view.ViewGroup
//import android.widget.CheckBox
//import android.widget.TextView
//import androidx.recyclerview.widget.RecyclerView
//import com.example.a430project.R
//
//class TaskAdapter(
//    private val tasks: MutableList<Task>,
//    private val onTaskModified: () -> Unit
//) : RecyclerView.Adapter<TaskAdapter.TaskViewHolder>() {
//
//    class TaskViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
//        val titleTextView: TextView = itemView.findViewById(R.id.task_title)
//        val completeCheckBox: CheckBox = itemView.findViewById(R.id.task_checkbox)
//    }
//
//    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
//        val view = LayoutInflater.from(parent.context)
//            .inflate(R.layout.item_task, parent, false)
//        return TaskViewHolder(view)
//    }
//
//    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
//        val currentTask = tasks[position]
//        holder.titleTextView.text = currentTask.title
//        holder.completeCheckBox.isChecked = currentTask.isCompleted
//
//        holder.completeCheckBox.setOnCheckedChangeListener { _, isChecked ->
//            currentTask.isCompleted = isChecked
//            onTaskModified()
//        }
//
//        holder.itemView.setOnLongClickListener {
//            tasks.removeAt(position)
//            notifyItemRemoved(position)
//            onTaskModified()
//            true
//        }
//    }
//
//    override fun getItemCount() = tasks.size
//}