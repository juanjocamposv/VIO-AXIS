package com.abr.prueba

data class BusActivo(
    val recorridoId: String,
    val rutaNombre: String,
    val siguienteParada: String,
    val etaMinutos: Int?,
    val distanciaKm: Double,      // distancia desde el usuario al bus
    val latitudBus: Double,
    val longitudBus: Double,
    val numeroBus: Int = 1        // 1, 2, 3 — asignado por orden de cercanía
)