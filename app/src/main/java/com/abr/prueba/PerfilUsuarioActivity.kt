package com.abr.prueba

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

class PerfilUsuarioActivity : AppCompatActivity() {

    private lateinit var tvIniciales: TextView
    private lateinit var tvNombre: TextView
    private lateinit var tvInfoNombre: TextView
    private lateinit var tvInfoEmail: TextView
    private lateinit var tvInfoTelefono: TextView
    private lateinit var btnCerrarSesion: LinearLayout

    private val auth = FirebaseAuth.getInstance()
    private val db   = FirebaseDatabase.getInstance().reference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_perfil_usuario)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Mi perfil"

        tvIniciales       = findViewById(R.id.tvInicialesAvatar)
        tvNombre          = findViewById(R.id.tvNombrePerfil)
        tvInfoNombre      = findViewById(R.id.tvInfoNombre)
        tvInfoEmail       = findViewById(R.id.tvInfoEmail)
        tvInfoTelefono    = findViewById(R.id.tvInfoTelefono)
        btnCerrarSesion   = findViewById(R.id.btnCerrarSesion)

        cargarPerfil()

        btnCerrarSesion.setOnClickListener { confirmarCerrarSesion() }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun cargarPerfil() {
        val uid = auth.currentUser?.uid ?: return

        db.child("users").child(uid)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val user = snapshot.getValue(User::class.java)

                    val nombre    = user?.name     ?: snapshot.child("name").getValue(String::class.java)     ?: ""
                    val apellidos = user?.apellidos ?: snapshot.child("apellidos").getValue(String::class.java) ?: ""
                    val email     = user?.email     ?: auth.currentUser?.email ?: "—"
                    val telefono  = user?.telefono  ?: snapshot.child("telefono").getValue(String::class.java) ?: "—"

                    val nombreCompleto = if (apellidos.isNotEmpty()) "$nombre $apellidos" else nombre
                    val iniciales = buildString {
                        if (nombre.isNotEmpty())    append(nombre.first().uppercaseChar())
                        if (apellidos.isNotEmpty()) append(apellidos.first().uppercaseChar())
                    }.ifEmpty { "?" }

                    tvIniciales.text    = iniciales
                    tvNombre.text       = nombreCompleto.ifEmpty { email }
                    tvInfoNombre.text   = nombreCompleto.ifEmpty { "—" }
                    tvInfoEmail.text    = email
                    tvInfoTelefono.text = telefono.ifEmpty { "No registrado" }
                }

                override fun onCancelled(error: DatabaseError) {
                    Toast.makeText(this@PerfilUsuarioActivity,
                        "Error al cargar perfil", Toast.LENGTH_SHORT).show()
                }
            })
    }

    private fun confirmarCerrarSesion() {
        AlertDialog.Builder(this)
            .setTitle("Cerrar sesión")
            .setMessage("¿Seguro que quieres cerrar sesión?")
            .setPositiveButton("Cerrar sesión") { _, _ ->
                auth.signOut()
                Toast.makeText(this, "Sesión cerrada", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, Login::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}