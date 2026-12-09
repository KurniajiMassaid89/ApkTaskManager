package com.example.tugasku

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.messaging.FirebaseMessaging

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var adapter: TaskAdapter
    private var snapshotListener: ListenerRegistration? = null

    private var allTasks: List<Task> = emptyList()
    private var currentFilter: String = "SEMUA"

    private lateinit var btnFilterSemua: Button
    private lateinit var btnFilterBelum: Button
    private lateinit var btnFilterSelesai: Button
    private lateinit var tvTaskCount: TextView
    private lateinit var tvEmptyState: TextView

    private val requestNotifPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(this, "Izin notifikasi ditolak", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val currentUser = auth.currentUser
        if (currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        findViewById<TextView>(R.id.tvUserEmail).text = currentUser.email ?: "Mahasiswa"
        tvTaskCount = findViewById(R.id.tvTaskCount)
        tvEmptyState = findViewById(R.id.tvEmptyState)

        val rvTasks = findViewById<RecyclerView>(R.id.rvTasks)
        rvTasks.layoutManager = LinearLayoutManager(this)
        adapter = TaskAdapter(
            taskList = emptyList(),
            onToggleDone = { task, isDone ->
                db.collection("tasks").document(task.id).update("isDone", isDone)
            },
            onEditClick = { task -> tampilkanDialogTugas(task) },
            onDeleteClick = { task ->
                AlertDialog.Builder(this)
                    .setTitle("Hapus Tugas")
                    .setMessage("Hapus tugas \"${task.title}\"?")
                    .setPositiveButton("Hapus") { _, _ ->
                        db.collection("tasks").document(task.id).delete()
                            .addOnSuccessListener {
                                Toast.makeText(this, "Tugas dihapus", Toast.LENGTH_SHORT).show()
                            }
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        )
        rvTasks.adapter = adapter

        btnFilterSemua = findViewById(R.id.btnFilterSemua)
        btnFilterBelum = findViewById(R.id.btnFilterBelum)
        btnFilterSelesai = findViewById(R.id.btnFilterSelesai)

        btnFilterSemua.setOnClickListener {
            currentFilter = "SEMUA"
            terapkanFilter()
        }
        btnFilterBelum.setOnClickListener {
            currentFilter = "BELUM"
            terapkanFilter()
        }
        btnFilterSelesai.setOnClickListener {
            currentFilter = "SELESAI"
            terapkanFilter()
        }
        updateTampilanTombolFilter()

        findViewById<FloatingActionButton>(R.id.fabAddTask).setOnClickListener {
            tampilkanDialogTugas(null)
        }

        // Fitur Logout dengan Konfirmasi
        findViewById<Button>(R.id.btnLogout).setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Konfirmasi Logout")
                .setMessage("Keluar dari akun ${currentUser.email}?")
                .setPositiveButton("Logout") { _, _ ->
                    snapshotListener?.remove()
                    auth.signOut()
                    Toast.makeText(this, "Berhasil logout", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(this, LoginActivity::class.java))
                    finish()
                }
                .setNegativeButton("Batal", null)
                .show()
        }

        mintaIzinNotifikasiDanToken()
    }

    override fun onStart() {
        super.onStart()
        val uid = auth.currentUser?.uid ?: return

        snapshotListener = db.collection("tasks")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snapshots, error ->
                if (error != null) {
                    Toast.makeText(this, "Gagal memuat data: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }
                allTasks = snapshots?.documents?.mapNotNull { doc ->
                    doc.toObject(Task::class.java)?.apply { id = doc.id }
                }?.sortedByDescending { it.createdAt } ?: emptyList()

                terapkanFilter()
            }
    }

    override fun onStop() {
        super.onStop()
        snapshotListener?.remove()
    }

    private fun terapkanFilter() {
        updateTampilanTombolFilter()
        val hasilFilter = when (currentFilter) {
            "BELUM" -> allTasks.filter { !it.isDone }
            "SELESAI" -> allTasks.filter { it.isDone }
            else -> allTasks
        }
        adapter.updateData(hasilFilter)
        tvTaskCount.text = "Daftar Tugas (${hasilFilter.size})"
        tvEmptyState.visibility = if (hasilFilter.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun updateTampilanTombolFilter() {
        val aktifBg = Color.parseColor("#1E3A8A")
        val nonAktifBg = Color.parseColor("#E2E8F0")
        val nonAktifText = Color.parseColor("#1E293B")

        btnFilterSemua.setBackgroundColor(if (currentFilter == "SEMUA") aktifBg else nonAktifBg)
        btnFilterSemua.setTextColor(if (currentFilter == "SEMUA") Color.WHITE else nonAktifText)

        btnFilterBelum.setBackgroundColor(if (currentFilter == "BELUM") aktifBg else nonAktifBg)
        btnFilterBelum.setTextColor(if (currentFilter == "BELUM") Color.WHITE else nonAktifText)

        btnFilterSelesai.setBackgroundColor(if (currentFilter == "SELESAI") aktifBg else nonAktifBg)
        btnFilterSelesai.setTextColor(if (currentFilter == "SELESAI") Color.WHITE else nonAktifText)
    }

    private fun tampilkanDialogTugas(taskEdit: Task?) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }

        val etTitle = EditText(this).apply {
            hint = "Judul Tugas (mis. Laporan Firebase)"
            setText(taskEdit?.title ?: "")
        }
        val etCourse = EditText(this).apply {
            hint = "Mata Kuliah (mis. Pemrograman Mobile)"
            setText(taskEdit?.course ?: "")
        }
        val etDeadline = EditText(this).apply {
            hint = "Deadline (mis. 15 Des 2026)"
            setText(taskEdit?.deadline ?: "")
        }

        layout.addView(etTitle)
        layout.addView(etCourse)
        layout.addView(etDeadline)

        AlertDialog.Builder(this)
            .setTitle(if (taskEdit == null) "Tambah Tugas Baru" else "Edit Tugas")
            .setView(layout)
            .setPositiveButton("Simpan") { _, _ ->
                val title = etTitle.text.toString().trim()
                val course = etCourse.text.toString().trim()
                val deadline = etDeadline.text.toString().trim()
                val uid = auth.currentUser?.uid ?: return@setPositiveButton

                if (title.isEmpty()) {
                    Toast.makeText(this, "Judul tugas tidak boleh kosong", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                if (taskEdit == null) {
                    val dataBaru = hashMapOf(
                        "title" to title,
                        "course" to course,
                        "deadline" to deadline,
                        "isDone" to false,
                        "userId" to uid,
                        "createdAt" to System.currentTimeMillis()
                    )
                    db.collection("tasks").add(dataBaru)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Tugas berhasil ditambahkan", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(this, "Gagal simpan: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                } else {
                    val updateData = mapOf(
                        "title" to title,
                        "course" to course,
                        "deadline" to deadline
                    )
                    db.collection("tasks").document(taskEdit.id).update(updateData)
                        .addOnSuccessListener {
                            Toast.makeText(this, "Tugas diperbarui", Toast.LENGTH_SHORT).show()
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(this, "Gagal update: ${e.message}", Toast.LENGTH_LONG).show()
                        }
                }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun mintaIzinNotifikasiDanToken() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            Log.d("FCM_TOKEN", "Token FCM Saya: $token")
        }
    }
}