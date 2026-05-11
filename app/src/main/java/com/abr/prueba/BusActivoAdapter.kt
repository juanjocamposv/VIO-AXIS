package com.abr.prueba

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class BusActivoAdapter(
    private val lista: List<BusActivo>,
    private val onClickBus: (BusActivo) -> Unit
) : RecyclerView.Adapter<BusActivoAdapter.ViewHolder>() {

    // Paleta de colores por número de bus (hasta 3)
    private val colores = listOf(
        "#E05A1E",   // Bus 1 — naranja
        "#007AFF",   // Bus 2 — azul
        "#30D158"    // Bus 3 — verde
    )

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val layoutCirculo: LinearLayout = view.findViewById(R.id.layoutCirculoBus)
        val tvNumero: TextView          = view.findViewById(R.id.tvNumeroBus)
        val tvNombreRuta: TextView      = view.findViewById(R.id.tvNombreRutaBus)
        val tvSiguienteParada: TextView = view.findViewById(R.id.tvSiguienteParadaBus)
        val tvDistancia: TextView       = view.findViewById(R.id.tvDistanciaBus)
        val tvEta: TextView             = view.findViewById(R.id.tvEtaBus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(LayoutInflater.from(parent.context)
            .inflate(R.layout.item_bus_activo, parent, false))

    override fun getItemCount() = lista.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val bus    = lista[position]
        val color  = colores.getOrElse(position) { "#B0978E" }
        val colorInt = Color.parseColor(color)

        // Círculo de color
        holder.layoutCirculo.backgroundTintList =
            android.content.res.ColorStateList.valueOf(colorInt)
        holder.tvNumero.text = "Bus ${position + 1}"

        // Datos
        holder.tvNombreRuta.text      = "Bus ${position + 1} — ${bus.siguienteParada.ifEmpty { "En ruta" }}"
        holder.tvSiguienteParada.text = "Próxima: ${bus.siguienteParada.ifEmpty { "—" }}"
        holder.tvDistancia.text       = if (bus.distanciaKm < 1.0)
            "${"%.0f".format(bus.distanciaKm * 1000)} m de distancia"
        else
            "${"%.1f".format(bus.distanciaKm)} km de distancia"

        holder.tvEta.text             = if (bus.etaMinutos != null) "${bus.etaMinutos} min" else "En ruta"
        holder.tvEta.setTextColor(colorInt)

        holder.itemView.setOnClickListener { onClickBus(bus) }
    }

    fun colorParaBus(index: Int): Int =
        Color.parseColor(colores.getOrElse(index) { "#B0978E" })
}