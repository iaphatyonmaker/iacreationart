package com.iacreationart.deepseeklocal

import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class MessageAdapter(
    private val messages: List<Message>
) : RecyclerView.Adapter<MessageAdapter.ViewHolder>() {

    class ViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val root: LinearLayout = view as LinearLayout
        val text: TextView = view.findViewById(R.id.text_message)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_message, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val message = messages[position]
        val params = holder.itemView.layoutParams as ViewGroup.MarginLayoutParams
        if (message.isUser) {
            params.marginStart = 96
            params.marginEnd = 16
            holder.root.gravity = Gravity.END
            holder.text.setBackgroundResource(R.drawable.bg_user_message)
        } else {
            params.marginStart = 16
            params.marginEnd = 96
            holder.root.gravity = Gravity.START
            holder.text.setBackgroundResource(R.drawable.bg_assistant_message)
        }
        holder.itemView.layoutParams = params
        holder.text.text = if (message.text.isBlank()) "…" else message.text
    }

    override fun getItemCount(): Int = messages.size
}
