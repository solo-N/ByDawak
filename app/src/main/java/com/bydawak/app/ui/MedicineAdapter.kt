package com.bydawak.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bydawak.app.R
import com.bydawak.app.data.Medicine
import java.util.Locale

class MedicineAdapter : RecyclerView.Adapter<MedicineAdapter.Row>() {

    private val items = ArrayList<Medicine>()

    fun submit(list: List<Medicine>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Row {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_medicine, parent, false)
        return Row(v)
    }

    override fun onBindViewHolder(holder: Row, position: Int) {
        val m = items[position]
        holder.name.text = m.name
        holder.price.text = String.format(Locale.US, "%.2f", m.priceCents / 100.0)
        // A price that came with the catalogue and has not been checked here says so.
        val label = when {
            m.priceFlag == "review" -> "check price"
            m.priceSource == "seed" -> "not checked"
            else -> null
        }
        if (label == null) {
            holder.tag.visibility = View.GONE
        } else {
            holder.tag.visibility = View.VISIBLE
            holder.tag.text = label
        }
    }

    class Row(v: View) : RecyclerView.ViewHolder(v) {
        val name: TextView = v.findViewById(R.id.name)
        val price: TextView = v.findViewById(R.id.price)
        val tag: TextView = v.findViewById(R.id.tag)
    }
}
