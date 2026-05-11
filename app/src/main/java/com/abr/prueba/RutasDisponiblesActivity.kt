package com.abr.prueba

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.database.*

class RutasDisponiblesActivity : AppCompatActivity() {

    private lateinit var recycler: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvSin: TextView

    private val db = FirebaseDatabase.getInstance().reference

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_listas_rutas)   // reutiliza el layout existente

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Rutas disponibles"

        recycler    = findViewById(R.id.recyclerRutas)
        progressBar = findViewById(R.id.progressBarRutas)
        tvSin       = findViewById(R.id.tvSinRutas)

        val listaRutas = mutableListOf<Ruta>()

        // Adapter de solo lectura: el lambda de click simplemente no hace nada
        val adapter = RutaAdapter(listaRutas) { /* solo lectura — sin acción */ }
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        progressBar.visibility = View.VISIBLE
        db.child("rutas").addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                listaRutas.clear()
                for (snap in snapshot.children) {
                    val ruta = snap.getValue(Ruta::class.java)
                    if (ruta != null && ruta.activa) listaRutas.add(ruta)
                }
                listaRutas.sortBy { it.nombre }
                adapter.notifyDataSetChanged()
                progressBar.visibility = View.GONE
                tvSin.visibility = if (listaRutas.isEmpty()) View.VISIBLE else View.GONE
            }
            override fun onCancelled(error: DatabaseError) {
                progressBar.visibility = View.GONE
                Toast.makeText(this@RutasDisponiblesActivity,
                    "Error al cargar rutas", Toast.LENGTH_SHORT).show()
            }
        })
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
}