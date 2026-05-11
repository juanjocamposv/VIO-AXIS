package com.abr.prueba

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

class HomeUsuarioActivity : AppCompatActivity() {

    private lateinit var btnVerMapa: LinearLayout
    private lateinit var btnMiPerfil: LinearLayout
    private lateinit var tvNombreUsuario: TextView

    private val auth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home_usuario)

        supportActionBar?.setDisplayHomeAsUpEnabled(false)

        btnVerMapa      = findViewById(R.id.btnVerMapa)
        btnMiPerfil     = findViewById(R.id.btnMiPerfil)
        tvNombreUsuario = findViewById(R.id.tvNombreUsuario)

        mostrarNombreUsuario()

        // "Ver rutas y buses" → primero seleccionar ruta
        btnVerMapa.setOnClickListener {
            startActivity(Intent(this, SeleccionarRutaUsuarioActivity::class.java))
        }

        btnMiPerfil.setOnClickListener {
            startActivity(Intent(this, PerfilUsuarioActivity::class.java))
        }
    }

    private fun mostrarNombreUsuario() {
        val uid = auth.currentUser?.uid ?: return
        FirebaseDatabase.getInstance().reference
            .child("users").child(uid)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val nombre = snapshot.child("name").getValue(String::class.java) ?: ""
                    if (nombre.isNotEmpty()) tvNombreUsuario.text = nombre
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { /* raíz */ }
}