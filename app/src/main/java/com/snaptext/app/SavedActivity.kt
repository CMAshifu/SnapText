package com.snaptext.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Bundle
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class SavedActivity : AppCompatActivity() {

    private lateinit var listView: RecyclerView
    private lateinit var empty: TextView
    private val items = mutableListOf<SavedText>()
    private val adapter = SavedAdapter()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_saved)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        title = getString(R.string.saved_texts)
        supportActionBar?.subtitle = getString(R.string.swipe_hint)

        listView = findViewById(R.id.savedList)
        empty = findViewById(R.id.emptyText)
        listView.layoutManager = LinearLayoutManager(this)
        listView.adapter = adapter
        ItemTouchHelper(SwipeCallback()).attachToRecyclerView(listView)
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.slide_in_left, android.R.anim.slide_out_right)
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, 1, 0, R.string.delete_all)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == 1) {
            if (items.isEmpty()) return true
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.delete_all)
                .setMessage(R.string.delete_all_confirm)
                .setPositiveButton(R.string.delete) { _, _ -> SavedStore.clear(this); reload() }
                .setNegativeButton(R.string.cancel, null)
                .show()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun reload() {
        items.clear()
        items.addAll(SavedStore.all(this))
        @Suppress("NotifyDataSetChanged")
        adapter.notifyDataSetChanged()
        updateEmpty()
    }

    private fun updateEmpty() {
        empty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun copy(text: String) {
        getSystemService(ClipboardManager::class.java)
            .setPrimaryClip(ClipData.newPlainText("SnapText", text))
        if (Build.VERSION.SDK_INT < 33) toast(getString(R.string.copied))
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, getString(R.string.share)))
    }

    private fun edit(item: SavedText) {
        val box = EditText(this).apply {
            setText(item.text)
            minLines = 4
            setPadding(48, 24, 48, 24)
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.edit)
            .setView(box)
            .setPositiveButton(R.string.save) { _, _ ->
                val t = box.text.toString().trim()
                if (t.isNotEmpty()) { SavedStore.update(this, item.id, t); reload() }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Deletes right away and offers Undo. */
    private fun deleteAt(position: Int) {
        if (position !in items.indices) return
        val item = items.removeAt(position)
        adapter.notifyItemRemoved(position)
        SavedStore.delete(this, item.id)
        updateEmpty()
        Snackbar.make(findViewById(R.id.savedRoot), R.string.text_deleted, Snackbar.LENGTH_LONG)
            .setAction(R.string.undo) {
                val at = position.coerceIn(0, items.size)
                SavedStore.insert(this, item, at)
                items.add(at, item)
                adapter.notifyItemInserted(at)
                listView.scrollToPosition(at)
                updateEmpty()
            }
            .show()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    // ---------- List ----------

    inner class Holder(v: View) : RecyclerView.ViewHolder(v) {
        val text: TextView = v.findViewById(R.id.itemText)
        val date: TextView = v.findViewById(R.id.itemDate)
    }

    inner class SavedAdapter : RecyclerView.Adapter<Holder>() {
        override fun getItemCount() = items.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val v = LayoutInflater.from(parent.context).inflate(R.layout.item_saved, parent, false)
            val h = Holder(v)
            fun current() = items.getOrNull(h.bindingAdapterPosition)
            v.setOnClickListener { current()?.let { copy(it.text) } }
            v.findViewById<View>(R.id.itemCopy).setOnClickListener { current()?.let { copy(it.text) } }
            v.findViewById<View>(R.id.itemShare).setOnClickListener { current()?.let { share(it.text) } }
            v.findViewById<View>(R.id.itemEdit).setOnClickListener { current()?.let { edit(it) } }
            v.findViewById<View>(R.id.itemDelete).setOnClickListener { deleteAt(h.bindingAdapterPosition) }
            return h
        }

        override fun onBindViewHolder(h: Holder, position: Int) {
            val item = items[position]
            h.text.text = item.text
            h.date.text = DateUtils.getRelativeDateTimeString(
                this@SavedActivity, item.time, DateUtils.MINUTE_IN_MILLIS, DateUtils.WEEK_IN_MILLIS, 0
            )
        }
    }

    // ---------- Swipe: right = copy, left = delete ----------

    inner class SwipeCallback : ItemTouchHelper.SimpleCallback(
        0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT
    ) {
        private val green = Color.parseColor("#2E7D32")
        private val red = Color.parseColor("#C62828")
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 16f * resources.displayMetrics.scaledDensity
            isFakeBoldText = true
        }
        private val radius = 12f * resources.displayMetrics.density
        private val pad = 20f * resources.displayMetrics.density

        override fun onMove(
            rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder
        ) = false

        override fun getSwipeThreshold(vh: RecyclerView.ViewHolder) = 0.35f

        override fun onSwiped(vh: RecyclerView.ViewHolder, direction: Int) {
            val pos = vh.bindingAdapterPosition
            if (pos == RecyclerView.NO_POSITION) return
            if (direction == ItemTouchHelper.RIGHT) {
                copy(items[pos].text)
                adapter.notifyItemChanged(pos) // slide the card back
            } else {
                deleteAt(pos)
            }
        }

        override fun onChildDraw(
            c: Canvas, rv: RecyclerView, vh: RecyclerView.ViewHolder,
            dX: Float, dY: Float, actionState: Int, isActive: Boolean
        ) {
            val v = vh.itemView
            if (dX != 0f) {
                val right = dX > 0
                bg.color = if (right) green else red
                c.drawRoundRect(
                    RectF(v.left.toFloat(), v.top.toFloat(), v.right.toFloat(), v.bottom.toFloat()),
                    radius, radius, bg
                )
                val text = getString(if (right) R.string.copy else R.string.delete)
                val y = v.top + v.height / 2f - (label.descent() + label.ascent()) / 2f
                val x = if (right) v.left + pad else v.right - pad - label.measureText(text)
                c.drawText(text, x, y, label)
            }
            super.onChildDraw(c, rv, vh, dX, dY, actionState, isActive)
        }
    }
}
