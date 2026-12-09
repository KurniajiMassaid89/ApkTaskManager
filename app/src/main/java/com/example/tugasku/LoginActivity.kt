package com.example.tugasku

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        auth = FirebaseAuth.getInstance()

        if (auth.currentUser != null) {
            pindahKeMain()
            return
        }

        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val tvForgotPassword = findViewById<TextView>(R.id.tvForgotPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val btnRegister = findViewById<Button>(R.id.btnRegister)

        // Fitur Tugas Rumah 1: Reset Password
        tvForgotPassword.setOnClickListener {
            tampilkanDialogResetPassword(etEmail.text.toString().trim())
        }

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()
            if (email.isEmpty() || password.length < 6) {
                Toast.makeText(this, "Isi email valid & password min. 6 karakter", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            auth.signInWithEmailAndPassword(email, password)
                .addOnSuccessListener {
                    Toast.makeText(this, "Login berhasil!", Toast.LENGTH_SHORT).show()
                    pindahKeMain()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Login gagal: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }

        btnRegister.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString().trim()
            if (email.isEmpty() || password.length < 6) {
                Toast.makeText(this, "Isi email valid & password min. 6 karakter", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            auth.createUserWithEmailAndPassword(email, password)
                .addOnSuccessListener {
                    Toast.makeText(this, "Akun berhasil dibuat!", Toast.LENGTH_SHORT).show()
                    pindahKeMain()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Register gagal: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun tampilkanDialogResetPassword(emailAwal: String) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etResetEmail = EditText(this).apply {
            hint = "Masukkan email akun terdaftar"
            setText(emailAwal)
        }
        container.addView(etResetEmail)

        AlertDialog.Builder(this)
            .setTitle("Reset Password")
            .setMessage("Tautan atur ulang password akan dikirim ke email kamu.")
            .setView(container)
            .setPositiveButton("Kirim Email") { _, _ ->
                val email = etResetEmail.text.toString().trim()
                if (email.isEmpty()) {
                    Toast.makeText(this, "Email tidak boleh kosong", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                FirebaseAuth.getInstance().sendPasswordResetEmail(email)
                    .addOnSuccessListener {
                        AlertDialog.Builder(this)
                            .setTitle("Email Terkirim")
                            .setMessage("Link reset password berhasil dikirim ke $email. Silakan cek kotak masuk atau folder Spam.")
                            .setPositiveButton("OK", null)
                            .show()
                    }
                    .addOnFailureListener { e ->
                        AlertDialog.Builder(this)
                            .setTitle("Gagal Mengirim")
                            .setMessage("Gagal mengirim email reset: ${e.message}")
                            .setPositiveButton("Tutup", null)
                            .show()
                    }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun pindahKeMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}