package com.abr.prueba

import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class Signup : AppCompatActivity() {

    private lateinit var nombre: EditText
    private lateinit var apellidos: EditText
    private lateinit var telefono: EditText
    private lateinit var email: EditText
    private lateinit var password: EditText
    private lateinit var passwordVerif: EditText
    private lateinit var btnGuardar: Button
    private lateinit var tabLogin: Button
    private lateinit var tabSignup: Button

    // Selector de rol
    private lateinit var optionConductor: LinearLayout
    private lateinit var optionUsuario: LinearLayout
    private lateinit var checkConductor: TextView
    private lateinit var checkUsuario: TextView
    private var rolSeleccionado = ""   // "conductor" | "usuario" — vacío = sin seleccionar

    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_signup)
        auth = FirebaseAuth.getInstance()

        nombre        = findViewById(R.id.nombre)
        apellidos     = findViewById(R.id.apellidos)
        telefono      = findViewById(R.id.telefono)
        email         = findViewById(R.id.email)
        password      = findViewById(R.id.password)
        passwordVerif = findViewById(R.id.passwordVerif)
        btnGuardar    = findViewById(R.id.guardar)
        tabLogin      = findViewById(R.id.tabLogin)
        tabSignup     = findViewById(R.id.tabSignup)
        optionConductor = findViewById(R.id.optionConductor)
        optionUsuario   = findViewById(R.id.optionUsuario)
        checkConductor  = findViewById(R.id.checkConductor)
        checkUsuario    = findViewById(R.id.checkUsuario)

        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Crear cuenta"

        tabLogin.setOnClickListener { finish() }
        tabSignup.setOnClickListener { /* ya activo */ }

        optionConductor.setOnClickListener { seleccionarRol("conductor") }
        optionUsuario.setOnClickListener   { seleccionarRol("usuario") }

        btnGuardar.setOnClickListener { validarYRegistrar() }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun seleccionarRol(rol: String) {
        rolSeleccionado = rol

        // Actualizar visual: opción seleccionada → borde naranja + check lleno
        if (rol == "conductor") {
            optionConductor.setBackgroundResource(R.drawable.btn_outline_orange)
            optionUsuario.setBackgroundResource(R.drawable.bg_tab_container)
            checkConductor.text      = "●"
            checkConductor.setTextColor(getColor(android.R.color.holo_orange_dark))
            checkUsuario.text        = "○"
            checkUsuario.setTextColor(resources.getColor(android.R.color.darker_gray, null))
        } else {
            optionUsuario.setBackgroundResource(R.drawable.btn_outline_orange)
            optionConductor.setBackgroundResource(R.drawable.bg_tab_container)
            checkUsuario.text        = "●"
            checkUsuario.setTextColor(getColor(android.R.color.holo_orange_dark))
            checkConductor.text      = "○"
            checkConductor.setTextColor(resources.getColor(android.R.color.darker_gray, null))
        }
    }

    private fun validarYRegistrar() {
        val nom   = nombre.text.toString().trim()
        val ape   = apellidos.text.toString().trim()
        val tel   = telefono.text.toString().trim()
        val em    = email.text.toString().trim()
        val pass  = password.text.toString().trim()
        val verif = passwordVerif.text.toString().trim()

        if (nom.isEmpty())   { nombre.error = "Requerido";              return }
        if (ape.isEmpty())   { apellidos.error = "Requerido";           return }
        if (tel.isEmpty())   { telefono.error = "Requerido";            return }
        if (em.isEmpty())    { email.error = "Requerido";               return }
        if (pass.isEmpty())  { password.error = "Requerido";            return }
        if (pass.length < 6) { password.error = "Mínimo 6 caracteres"; return }
        if (pass != verif)   { passwordVerif.error = "No coinciden";    return }
        if (rolSeleccionado.isEmpty()) {
            Toast.makeText(this, "Selecciona un tipo de usuario", Toast.LENGTH_SHORT).show()
            return
        }

        btnGuardar.isEnabled = false
        btnGuardar.text      = "Creando cuenta…"

        auth.createUserWithEmailAndPassword(em, pass)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""
                    guardarEnFirebase(nom, ape, tel, em, pass, uid, rolSeleccionado)
                } else {
                    btnGuardar.isEnabled = true
                    btnGuardar.text      = "Crear Cuenta →"
                    Toast.makeText(this, "Error: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                }
            }
    }

    private fun guardarEnFirebase(
        nombre: String, apellidos: String, telefono: String,
        email: String, password: String, uid: String, rol: String
    ) {
        val user = User(
            name      = nombre,
            email     = email,
            password  = password,
            uid       = uid,
            apellidos = apellidos,
            telefono  = telefono,
            rol       = rol,
            esAdmin   = false   // el admin se asigna manualmente en Firebase
        )

        FirebaseDatabase.getInstance().reference
            .child("users").child(uid)
            .setValue(user)
            .addOnCompleteListener {
                btnGuardar.isEnabled = true
                btnGuardar.text      = "Crear Cuenta →"
                Toast.makeText(this, "¡Cuenta creada! Inicia sesión", Toast.LENGTH_SHORT).show()
                val intent = Intent(this, Login::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                startActivity(intent)
                finish()
            }
            .addOnFailureListener { e ->
                btnGuardar.isEnabled = true
                btnGuardar.text      = "Crear Cuenta →"
                Toast.makeText(this, "Error al guardar: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }
}