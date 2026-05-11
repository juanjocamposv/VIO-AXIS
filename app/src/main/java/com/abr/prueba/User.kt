package com.abr.prueba

data class User(
    var name: String      = "",
    var email: String     = "",
    var password: String  = "",
    var uid: String       = "",
    var apellidos: String = "",
    var telefono: String  = "",
    var rol: String       = "usuario",   // "admin" | "conductor" | "usuario"
    var esAdmin: Boolean  = false        // legacy — se mantiene para no romper registros viejos
) {
    constructor() : this("", "", "", "", "", "", "usuario", false)

    constructor(name: String, email: String, password: String, uid: String)
            : this(name, email, password, uid, "", "", "usuario", false)
}