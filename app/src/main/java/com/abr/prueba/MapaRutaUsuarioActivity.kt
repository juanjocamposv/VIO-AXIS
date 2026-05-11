package com.abr.prueba

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.*
import android.location.Location
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.location.*
import com.google.android.gms.maps.*
import com.google.android.gms.maps.model.*
import com.google.firebase.database.*
import kotlin.math.*
import android.graphics.BitmapFactory

class MapaRutaUsuarioActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var googleMap: GoogleMap
    private lateinit var recyclerBuses: RecyclerView
    private lateinit var tvNombreRuta: TextView
    private lateinit var tvContador: TextView
    private lateinit var layoutSinBuses: View
    private lateinit var adapter: BusActivoAdapter

    private val db        = FirebaseDatabase.getInstance().reference
    private var rutaId    = ""
    private var rutaNombre = ""

    // Marcadores de buses — mapa de index → Marker (max 3)
    private val marcadoresBuses = mutableMapOf<Int, Marker>()

    private val busesActivos = mutableListOf<BusActivo>()
    private var recorridosListener: ValueEventListener? = null

    // Ubicación actual del usuario
    private var latUsuario = 0.0
    private var lngUsuario = 0.0
    private lateinit var fusedClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback

    private val PERM_REQUEST = 3001

    // Paleta — debe coincidir con BusActivoAdapter
    private val coloresHex = listOf("#E05A1E", "#007AFF", "#30D158")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mapa_ruta_usuario)

        rutaId     = intent.getStringExtra("rutaId")     ?: ""
        rutaNombre = intent.getStringExtra("rutaNombre")  ?: ""

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = rutaNombre

        tvNombreRuta   = findViewById(R.id.tvNombreRutaMapa)
        tvContador     = findViewById(R.id.tvContadorBusesMapa)
        layoutSinBuses = findViewById(R.id.layoutSinBusesRuta)
        recyclerBuses  = findViewById(R.id.recyclerBusesRuta)

        tvNombreRuta.text = rutaNombre

        adapter = BusActivoAdapter(busesActivos) { bus ->
            if (::googleMap.isInitialized && (bus.latitudBus != 0.0 || bus.longitudBus != 0.0)) {
                googleMap.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(LatLng(bus.latitudBus, bus.longitudBus), 17f)
                )
                marcadoresBuses[bus.numeroBus - 1]?.showInfoWindow()
            }
        }
        recyclerBuses.layoutManager = LinearLayoutManager(this)
        recyclerBuses.adapter = adapter

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), PERM_REQUEST
            )
        }

        fusedClient = LocationServices.getFusedLocationProviderClient(this)
        iniciarGPSUsuario()

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.mapRutaUsuario) as SupportMapFragment
        mapFragment.getMapAsync(this)
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    // ── GPS del usuario ───────────────────────────────────────────────────────
    private fun iniciarGPSUsuario() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) return

        locationCallback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { loc ->
                    latUsuario = loc.latitude
                    lngUsuario = loc.longitude
                    // Re-ordenar buses por cercanía al usuario cuando cambia su posición
                    if (busesActivos.isNotEmpty()) actualizarOrden()
                }
            }
        }

        val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L).build()
        fusedClient.requestLocationUpdates(req, locationCallback, Looper.getMainLooper())
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERM_REQUEST
            && grantResults.isNotEmpty()
            && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (::googleMap.isInitialized) googleMap.isMyLocationEnabled = true
            iniciarGPSUsuario()
        }
    }

    // ── Mapa ──────────────────────────────────────────────────────────────────
    override fun onMapReady(map: GoogleMap) {
        googleMap = map
        googleMap.uiSettings.isZoomControlsEnabled    = true
        googleMap.uiSettings.isMyLocationButtonEnabled = true
        googleMap.uiSettings.isCompassEnabled         = true

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            googleMap.isMyLocationEnabled = true
        }

        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(4.8697, -74.0436), 13f))

        cargarParadasRuta()
        escucharBusesActivos()
    }

    // ── Paradas fijas ─────────────────────────────────────────────────────────
    private fun cargarParadasRuta() {
        db.child("rutas").child(rutaId).child("puntos").get()
            .addOnSuccessListener { snap ->
                val puntos = mutableListOf<PuntoRuta>()
                for (ps in snap.children) ps.getValue(PuntoRuta::class.java)?.let { puntos.add(it) }
                puntos.sortBy { it.orden }
                if (puntos.isEmpty()) return@addOnSuccessListener

                // Marcadores de paradas
                puntos.forEach { punto ->
                    val pos = LatLng(punto.latitud, punto.longitud)
                    val hue = when (punto.tipo) {
                        "origen" -> BitmapDescriptorFactory.HUE_GREEN
                        "fin"    -> BitmapDescriptorFactory.HUE_RED
                        else     -> BitmapDescriptorFactory.HUE_AZURE
                    }
                    googleMap.addMarker(
                        MarkerOptions()
                            .position(pos)
                            .title("${punto.orden}. ${punto.nombre}")
                            .snippet("Parada · ${punto.tipo}")
                            .icon(BitmapDescriptorFactory.defaultMarker(hue))
                    )
                }

                googleMap.animateCamera(
                    CameraUpdateFactory.newLatLngZoom(
                        LatLng(puntos.first().latitud, puntos.first().longitud), 14f
                    )
                )

                // Polilínea por carreteras
                val coordenadas = puntos.map { LatLng(it.latitud, it.longitud) }

                RutaHelper.obtenerRutaPorCarretera(
                    puntos  = coordenadas,
                    onExito = { camino ->
                        googleMap.addPolyline(
                            PolylineOptions()
                                .addAll(camino)
                                .width(6f)
                                .color(android.graphics.Color.parseColor("#88E05A1E"))
                                .geodesic(true)
                        )
                    },
                    onError = {
                        // Respaldo con línea recta
                        googleMap.addPolyline(
                            PolylineOptions()
                                .addAll(coordenadas)
                                .width(5f)
                                .color(android.graphics.Color.parseColor("#88E05A1E"))
                        )
                    }
                )
            }
    }

    // ── Buses activos en tiempo real ──────────────────────────────────────────
    private fun escucharBusesActivos() {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val activos = snapshot.children.filter { snap ->
                    snap.child("rutaId").getValue(String::class.java) == rutaId &&
                            snap.child("estado").getValue(String::class.java) == "en_proceso"
                }

                if (activos.isEmpty()) {
                    busesActivos.clear()
                    limpiarMarcadoresBuses()
                    actualizarPanel()
                    return
                }

                db.child("rutas").child(rutaId).child("puntos").get()
                    .addOnSuccessListener { snapPuntos ->
                        val puntosRuta = mutableListOf<PuntoRuta>()
                        for (ps in snapPuntos.children) {
                            ps.getValue(PuntoRuta::class.java)?.let { puntosRuta.add(it) }
                        }
                        puntosRuta.sortBy { it.orden }

                        val candidatos = mutableListOf<BusActivo>()

                        activos.forEach { snap ->
                            val recorrido = snap.getValue(Recorrido::class.java) ?: return@forEach
                            val latBus = snap.child("ubicacionLat").getValue(Double::class.java) ?: 0.0
                            val lngBus = snap.child("ubicacionLng").getValue(Double::class.java) ?: 0.0

                            val puntosRegistradosIds = snap.child("puntosRegistrados")
                                .children
                                .mapNotNull { it.child("puntoId").getValue(String::class.java) }
                                .toSet()

                            val siguientePunto = puntosRuta.firstOrNull { it.id !in puntosRegistradosIds }

                            // Distancia del usuario al bus
                            val distKmUsuarioBus = if (latUsuario != 0.0 && latBus != 0.0)
                                haversineKm(latUsuario, lngUsuario, latBus, lngBus) else 999.0

                            // Distancia del bus al siguiente punto
                            val distKmBusPunto = if (siguientePunto != null && latBus != 0.0)
                                haversineKm(latBus, lngBus, siguientePunto.latitud, siguientePunto.longitud)
                            else null

                            // ETA = distancia bus→punto / velocidad promedio
                            // 30 km/h promedio urbano = 0.5 km/min
                            val etaMinutos: Int? = if (distKmBusPunto != null && distKmBusPunto > 0) {
                                val minutos = (distKmBusPunto / 30.0) * 60.0
                                minutos.roundToInt().coerceAtLeast(1)
                            } else null

                            candidatos.add(BusActivo(
                                recorridoId     = recorrido.id,
                                rutaNombre      = rutaNombre,
                                siguienteParada = siguientePunto?.nombre ?: "Último punto",
                                etaMinutos      = etaMinutos,
                                distanciaKm     = distKmUsuarioBus,
                                latitudBus      = latBus,
                                longitudBus     = lngBus
                            ))
                        }

                        // Ordenar por cercanía al usuario y tomar solo los 3 más cercanos
                        candidatos.sortBy { it.distanciaKm }
                        val top3 = candidatos.take(3)

                        busesActivos.clear()
                        busesActivos.addAll(top3.mapIndexed { i, bus ->
                            bus.copy(numeroBus = i + 1)
                        })

                        limpiarMarcadoresBuses()
                        colocarMarcadoresBuses()
                        actualizarPanel()
                    }
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        db.child("recorridos").addValueEventListener(listener)
        recorridosListener = listener
    }

    // Cuando cambia la posición del usuario, re-ordena sin volver a Firebase
    private fun actualizarOrden() {
        // Recalcular distancias con nueva posición del usuario
        val reordenados = busesActivos.map { bus ->
            val dist = if (latUsuario != 0.0 && bus.latitudBus != 0.0)
                haversineKm(latUsuario, lngUsuario, bus.latitudBus, bus.longitudBus) else bus.distanciaKm
            bus.copy(distanciaKm = dist)
        }.sortedBy { it.distanciaKm }

        busesActivos.clear()
        busesActivos.addAll(reordenados.mapIndexed { i, b -> b.copy(numeroBus = i + 1) })

        limpiarMarcadoresBuses()
        colocarMarcadoresBuses()
        adapter.notifyDataSetChanged()
    }

    // Dibuja los marcadores circulares de color en el mapa
    private fun colocarMarcadoresBuses() {
        busesActivos.forEachIndexed { i, bus ->
            if (bus.latitudBus == 0.0 && bus.longitudBus == 0.0) return@forEachIndexed
            val colorHex = coloresHex.getOrElse(i) { "#B0978E" }
            val icon     = crearIconoBus(colorHex, i + 1)
            val snippet   = buildString {
                append("Próxima: ${bus.siguienteParada}")
                if (bus.etaMinutos != null) append(" (~${bus.etaMinutos} min)")
            }
            val marker = googleMap.addMarker(
                MarkerOptions()
                    .position(LatLng(bus.latitudBus, bus.longitudBus))
                    .title("🚌 Bus ${i + 1}")
                    .snippet(snippet)
                    .icon(BitmapDescriptorFactory.fromBitmap(icon))
            )
            marker?.let { marcadoresBuses[i] = it }
        }
    }

    // Crea un Bitmap circular del color indicado con el número del bus
    private fun crearIconoBus(colorHex: String, numero: Int): Bitmap {
        val ancho  = 140
        val alto   = 100
        val bmp    = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        // Cargar la imagen del bus y escalarla al tamaño del ícono
        val busSrc = BitmapFactory.decodeResource(resources, R.drawable.bus_vio)
        val busScaled = Bitmap.createScaledBitmap(busSrc, ancho, alto - 20, true)

        // Dibujar el bus centrado
        canvas.drawBitmap(busScaled, 0f, 0f, null)

        // Círculo de color abajo a la derecha con el número
        val paintCirculo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor(colorHex)
            style = Paint.Style.FILL
        }
        val paintBorde = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color       = Color.WHITE
            style       = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val paintNumero = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color     = Color.WHITE
            textSize  = 18f
            textAlign = Paint.Align.CENTER
            typeface  = Typeface.DEFAULT_BOLD
        }

        val cx = ancho - 22f
        val cy = alto  - 18f
        val r  = 16f

        canvas.drawCircle(cx, cy, r, paintCirculo)
        canvas.drawCircle(cx, cy, r, paintBorde)
        canvas.drawText(numero.toString(), cx, cy + 6f, paintNumero)

        return bmp
    }

    private fun limpiarMarcadoresBuses() {
        marcadoresBuses.values.forEach { it.remove() }
        marcadoresBuses.clear()
    }

    private fun actualizarPanel() {
        adapter.notifyDataSetChanged()
        val n = busesActivos.size
        tvContador.text = "$n activo${if (n != 1) "s" else ""}"
        layoutSinBuses.visibility = if (n == 0) View.VISIBLE else View.GONE
    }

    private fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    override fun onDestroy() {
        super.onDestroy()
        recorridosListener?.let { db.child("recorridos").removeEventListener(it) }
        if (::locationCallback.isInitialized) fusedClient.removeLocationUpdates(locationCallback)
    }
}