package com.abr.prueba

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.firebase.database.*

class SeleccionarRutaUsuarioActivity : AppCompatActivity() {

    private lateinit var recycler: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvSin: TextView
    private lateinit var tvContador: TextView

    private val db = FirebaseDatabase.getInstance().reference

    // Par: la ruta + cuántos buses activos tiene
    data class RutaConBuses(val ruta: Ruta, var busesActivos: Int, var totalParadas: Int)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seleccionar_ruta_usuario)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Elige una ruta"

        recycler    = findViewById(R.id.recyclerRutasUsuario)
        progressBar = findViewById(R.id.progressBarRutasUsuario)
        tvSin       = findViewById(R.id.tvSinRutasUsuario)
        tvContador  = findViewById(R.id.tvContadorRutas)

        recycler.layoutManager = LinearLayoutManager(this)

        cargarRutas()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun cargarRutas() {
        progressBar.visibility = View.VISIBLE
        tvSin.visibility = View.GONE

        db.child("rutas").addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapRutas: DataSnapshot) {
                val rutas = mutableListOf<Ruta>()
                for (snap in snapRutas.children) {
                    val r = snap.getValue(Ruta::class.java)
                    if (r != null && r.activa) rutas.add(r)
                }
                rutas.sortBy { it.nombre }

                if (rutas.isEmpty()) {
                    progressBar.visibility = View.GONE
                    tvSin.visibility = View.VISIBLE
                    return
                }

                // Para cada ruta, contar buses activos y paradas
                val lista = rutas.map { RutaConBuses(it, 0, 0) }.toMutableList()
                var pendientes = lista.size

                lista.forEachIndexed { i, item ->
                    // Contar paradas (puntos de la ruta)
                    db.child("rutas").child(item.ruta.id).child("puntos")
                        .get().addOnSuccessListener { snapPuntos ->
                            item.totalParadas = snapPuntos.childrenCount.toInt()
                        }

                    // Contar recorridos en_proceso para esta ruta
                    db.child("recorridos")
                        .orderByChild("rutaId").equalTo(item.ruta.id)
                        .addListenerForSingleValueEvent(object : ValueEventListener {
                            override fun onDataChange(snapRec: DataSnapshot) {
                                item.busesActivos = snapRec.children
                                    .count { it.child("estado").getValue(String::class.java) == "en_proceso" }

                                if (--pendientes == 0) {
                                    progressBar.visibility = View.GONE
                                    val n = lista.size
                                    tvContador.text = "$n RUTA${if (n != 1) "S" else ""} DISPONIBLE${if (n != 1) "S" else ""}"

                                    recycler.adapter = RutasUsuarioAdapter(lista) { item ->
                                        startActivity(
                                            Intent(this@SeleccionarRutaUsuarioActivity,
                                                MapaRutaUsuarioActivity::class.java).apply {
                                                putExtra("rutaId",     item.ruta.id)
                                                putExtra("rutaNombre", item.ruta.nombre)
                                            }
                                        )
                                    }
                                }
                            }
                            override fun onCancelled(error: DatabaseError) {
                                if (--pendientes == 0) progressBar.visibility = View.GONE
                            }
                        })
                }
            }

            override fun onCancelled(error: DatabaseError) {
                progressBar.visibility = View.GONE
                Toast.makeText(this@SeleccionarRutaUsuarioActivity,
                    "Error al cargar rutas", Toast.LENGTH_SHORT).show()
            }
        })
    }
}

// ── Adapter inline para la lista de rutas ────────────────────────────────────
class RutasUsuarioAdapter(
    private val lista: List<SeleccionarRutaUsuarioActivity.RutaConBuses>,
    private val onClick: (SeleccionarRutaUsuarioActivity.RutaConBuses) -> Unit
) : RecyclerView.Adapter<RutasUsuarioAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val tvNombre: TextView  = view.findViewById(R.id.tvNombreRutaUsuario)
        val tvDesc: TextView    = view.findViewById(R.id.tvDescRutaUsuario)
        val tvBuses: TextView   = view.findViewById(R.id.tvBusesActivosRuta)
        val tvParadas: TextView = view.findViewById(R.id.tvParadasRuta)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
        LayoutInflater.from(parent.context).inflate(R.layout.item_ruta_usuario, parent, false)
    )

    override fun getItemCount() = lista.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = lista[position]
        holder.tvNombre.text  = item.ruta.nombre
        holder.tvDesc.text    = item.ruta.descripcion.ifEmpty { "Sin descripción" }
        holder.tvBuses.text   = "${item.busesActivos} bus${if (item.busesActivos != 1) "es" else ""} en ruta"
        holder.tvParadas.text = "${item.totalParadas} parada${if (item.totalParadas != 1) "s" else ""}"
        holder.itemView.setOnClickListener { onClick(item) }
    }
}