package com.slid3r.nothinglauncher

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class PhoneApp(
    val label: String,
    val packageName: String,
    val icon: Drawable
)

class AppGridAdapter(
    private var items: List<PhoneApp>,
    private val onClick: (PhoneApp) -> Unit,
    private val onLongClick: ((PhoneApp) -> Unit)? = null
) : RecyclerView.Adapter<AppGridAdapter.VH>() {

    private val monochromeFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.ivIcon)
        val label: TextView = v.findViewById(R.id.tvLabel)
    }

    fun updateList(newItems: List<PhoneApp>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app_icon, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val app = items[position]
        holder.icon.setImageDrawable(app.icon)
        holder.icon.colorFilter = monochromeFilter
        holder.label.text = app.label.uppercase()
        holder.itemView.setOnClickListener { onClick(app) }
        holder.itemView.setOnLongClickListener {
            onLongClick?.invoke(app)
            true
        }
    }

    override fun getItemCount(): Int = items.size
}
