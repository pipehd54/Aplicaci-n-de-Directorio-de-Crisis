package com.example.directoriocontactocrisis

import android.content.SharedPreferences
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.directoriocontactocrisis.ui.theme.DirectorioContactoCrisisTheme
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

// ----------------------------------------------------------
//                    CONSTANTES / PERSISTENCIA
// ----------------------------------------------------------

private const val PREFS_NAME = "directorio_prefs"
private const val KEY_USER_CONTACTS = "user_contacts"

// ----------------------------------------------------------
//                    MODELO DE DATOS
// ----------------------------------------------------------

enum class TipoAyuda {
    MEDICA,
    SEGURIDAD,
    EMOCIONAL
}

data class Contacto(
    val titulo: String,
    val numero: String,
    val descripcion: String,
    val tipo: TipoAyuda,
    val esFavorito: Boolean = false
)

// Contactos por defecto
val contactosDemo = listOf(
    Contacto("Línea Nacional de Emergencias", "123", "Atención inmediata para emergencias generales.", TipoAyuda.SEGURIDAD),
    Contacto("Bomberos", "119", "Incendios, rescates, materiales peligrosos.", TipoAyuda.SEGURIDAD),
    Contacto("Defensa Civil Colombiana", "132", "Apoyo y rescate en desastres.", TipoAyuda.SEGURIDAD),
    Contacto("Cruz Roja Colombiana", "144", "Primeros auxilios y salud.", TipoAyuda.MEDICA),
    Contacto("Fiscalía General de la Nación", "122", "Denuncias, desapariciones y violencia.", TipoAyuda.SEGURIDAD),
    Contacto("Línea de Apoyo Emocional", "018000000000", "Escucha y orientación emocional.", TipoAyuda.EMOCIONAL)
)

// ----------------------------------------------------------
//                      MAIN ACTIVITY
// ----------------------------------------------------------

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Preferencias y Gson para persistencia
        val sharedPrefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
        val gson = Gson()

        // Cargar contactos de usuario guardados previamente
        val contactosUsuarioIniciales = loadUserContacts(sharedPrefs, gson)

        setContent {
            DirectorioContactoCrisisTheme {

                val navController = rememberNavController()

                val contactosPorDefecto = remember {
                    mutableStateListOf<Contacto>().apply { addAll(contactosDemo) }
                }
                val contactosUsuario = remember {
                    mutableStateListOf<Contacto>().apply { addAll(contactosUsuarioIniciales) }
                }

                fun guardarContactosUsuario() {
                    saveUserContacts(sharedPrefs, gson, contactosUsuario.toList())
                }

                fun toggleFavorito(contacto: Contacto) {
                    val idxDef = contactosPorDefecto.indexOfFirst { it.numero == contacto.numero }
                    if (idxDef != -1) {
                        val actual = contactosPorDefecto[idxDef]
                        contactosPorDefecto[idxDef] = actual.copy(esFavorito = !actual.esFavorito)
                    }

                    val idxUsr = contactosUsuario.indexOfFirst { it.numero == contacto.numero }
                    if (idxUsr != -1) {
                        val actual = contactosUsuario[idxUsr]
                        contactosUsuario[idxUsr] = actual.copy(esFavorito = !actual.esFavorito)
                    }

                    guardarContactosUsuario()
                }

                NavHost(
                    navController = navController,
                    startDestination = "sos"   // Pantalla inicial: SOS
                ) {
                    // PANTALLA SOS
                    composable("sos") {
                        SosScreen(
                            onIrADirectorio = { navController.navigate("lista") },
                            onAyudaMedica = {
                                navController.navigate("lista/${TipoAyuda.MEDICA.name}")
                            },
                            onAyudaSeguridad = {
                                navController.navigate("lista/${TipoAyuda.SEGURIDAD.name}")
                            },
                            onAyudaEmocional = {
                                navController.navigate("lista/${TipoAyuda.EMOCIONAL.name}")
                            }
                        )
                    }

                    // LISTA COMPLETA SIN FILTRO (modo calma)
                    composable("lista") {
                        DirectorioCrisisApp(
                            contactosPorDefecto = contactosPorDefecto,
                            contactosUsuario = contactosUsuario,
                            tipoSeleccionado = null,
                            onContactoClick = { navController.navigate("detalle/${it.numero}") },
                            onAddClick = { navController.navigate("agregar") },
                            onToggleFavorito = { toggleFavorito(it) }
                        )
                    }

                    // LISTA FILTRADA POR TIPO (usada desde SOS)
                    composable(
                        "lista/{tipo}",
                        arguments = listOf(navArgument("tipo") { type = NavType.StringType })
                    ) {
                        val tipo = TipoAyuda.valueOf(it.arguments?.getString("tipo")!!)
                        DirectorioCrisisApp(
                            contactosPorDefecto = contactosPorDefecto,
                            contactosUsuario = contactosUsuario,
                            tipoSeleccionado = tipo,
                            onContactoClick = { c -> navController.navigate("detalle/${c.numero}") },
                            onAddClick = { navController.navigate("agregar") },
                            onToggleFavorito = { c -> toggleFavorito(c) }
                        )
                    }

                    // DETALLE / LLAMADA + EDITAR / ELIMINAR
                    composable(
                        "detalle/{numero}",
                        arguments = listOf(navArgument("numero") { type = NavType.StringType })
                    ) {
                        val numero = it.arguments?.getString("numero")!!
                        val contacto = (contactosPorDefecto + contactosUsuario)
                            .firstOrNull { c -> c.numero == numero }

                        val esUsuario = contactosUsuario.any { c -> c.numero == numero }

                        if (contacto != null) {
                            CallScreen(
                                contacto = contacto,
                                esUsuario = esUsuario,
                                onBack = { navController.popBackStack() },
                                onEditar = { c ->
                                    // solo permitimos editar contactos de usuario
                                    if (esUsuario) {
                                        navController.navigate("editar/${c.numero}")
                                    }
                                },
                                onEliminar = { c ->
                                    if (esUsuario) {
                                        contactosUsuario.removeAll { it.numero == c.numero }
                                        guardarContactosUsuario()
                                        navController.popBackStack() // Volver atrás después de eliminar
                                    }
                                }
                            )
                        }
                    }

                    // AGREGAR CONTACTO
                    composable("agregar") {
                        AddContactScreen(
                            onGuardar = { nuevo ->
                                contactosUsuario.add(nuevo)
                                guardarContactosUsuario()
                                navController.popBackStack()
                            },
                            onCancelar = { navController.popBackStack() }
                        )
                    }

                    // EDITAR CONTACTO (solo usuario)
                    composable(
                        "editar/{numero}",
                        arguments = listOf(navArgument("numero") { type = NavType.StringType })
                    ) {
                        val numero = it.arguments?.getString("numero")!!
                        val contactoInicial = contactosUsuario.firstOrNull { c -> c.numero == numero }

                        if (contactoInicial != null) {
                            AddContactScreen(
                                contactoInicial = contactoInicial,
                                onGuardar = { actualizado ->
                                    val idx = contactosUsuario.indexOfFirst { c -> c.numero == contactoInicial.numero }
                                    if (idx != -1) {
                                        contactosUsuario[idx] = actualizado
                                        guardarContactosUsuario()
                                    }
                                    navController.popBackStack()
                                },
                                onCancelar = { navController.popBackStack() }
                            )
                        } else {
                            // Si no se encuentra, simplemente volvemos atrás
                            navController.popBackStack()
                        }
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------
//               FUNCIONES DE PERSISTENCIA
// ----------------------------------------------------------

private fun loadUserContacts(prefs: SharedPreferences, gson: Gson): List<Contacto> {
    val json = prefs.getString(KEY_USER_CONTACTS, null) ?: return emptyList()
    return try {
        val type = object : TypeToken<List<Contacto>>() {}.type
        gson.fromJson<List<Contacto>>(json, type) ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }
}

private fun saveUserContacts(prefs: SharedPreferences, gson: Gson, contactos: List<Contacto>) {
    val json = gson.toJson(contactos)
    prefs.edit().putString(KEY_USER_CONTACTS, json).apply()
}

// ----------------------------------------------------------
//                  PANTALLA SOS
// ----------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SosScreen(
    onIrADirectorio: () -> Unit,
    onAyudaMedica: () -> Unit,
    onAyudaSeguridad: () -> Unit,
    onAyudaEmocional: () -> Unit
) {
    val context = LocalContext.current

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Ayuda rápida (SOS)", fontWeight = FontWeight.Bold)
                        Text(
                            "Presiona SOS o elige el tipo de ayuda",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .padding(24.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Parte superior: botón grande SOS
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Modo emergencia",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        onAyudaSeguridad()
                        Toast.makeText(
                            context,
                            "Abriendo contactos de emergencia",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                ) {
                    Text(
                        text = "SOS",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Parte media: tipo de ayuda
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Elige el tipo de ayuda",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAyudaMedica,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Emergencia médica")
                    }
                    Button(
                        onClick = onAyudaSeguridad,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Seguridad / violencia")
                    }
                    Button(
                        onClick = onAyudaEmocional,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Crisis emocional")
                    }
                }
            }

            // Parte inferior: acceso a modo calma
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Modo calma",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onIrADirectorio,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ver directorio completo")
                }
            }
        }
    }
}

// ----------------------------------------------------------
//                      LISTA PRINCIPAL
// ----------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DirectorioCrisisApp(
    contactosPorDefecto: List<Contacto>,
    contactosUsuario: List<Contacto>,
    tipoSeleccionado: TipoAyuda?,
    onContactoClick: (Contacto) -> Unit,
    onAddClick: () -> Unit,
    onToggleFavorito: (Contacto) -> Unit
) {
    val context = LocalContext.current

    val defecto = tipoSeleccionado?.let { t -> contactosPorDefecto.filter { it.tipo == t } }
        ?: contactosPorDefecto

    val usuario = tipoSeleccionado?.let { t -> contactosUsuario.filter { it.tipo == t } }
        ?: contactosUsuario

    val favoritos = (defecto + usuario).filter { it.esFavorito }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Directorio de crisis", fontWeight = FontWeight.Bold)
                        Text(
                            "Modo calma: consulta tus contactos",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Agregar")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            if (favoritos.isNotEmpty()) {
                item { SectionHeader("Favoritos") }
                items(favoritos) { c ->
                    ContactoCard(
                        contacto = c,
                        onClick = {
                            Toast.makeText(
                                context,
                                "Abriendo detalles de ${c.titulo}",
                                Toast.LENGTH_SHORT
                            ).show()
                            onContactoClick(c)
                        },
                        onToggleFavorito = { onToggleFavorito(c) }
                    )
                }
                item { Spacer(Modifier.height(24.dp)) }
            }

            item { SectionHeader("Por defecto") }
            items(defecto.filter { !it.esFavorito }) { c ->
                ContactoCard(
                    contacto = c,
                    onClick = {
                        Toast.makeText(
                            context,
                            "Abriendo detalles de ${c.titulo}",
                            Toast.LENGTH_SHORT
                        ).show()
                        onContactoClick(c)
                    },
                    onToggleFavorito = { onToggleFavorito(c) }
                )
            }

            item { Spacer(Modifier.height(24.dp)) }

            item { SectionHeader("Agregados por el usuario") }
            val usuarioSinFav = usuario.filter { !it.esFavorito }

            if (usuarioSinFav.isNotEmpty()) {
                items(usuarioSinFav) { c ->
                    ContactoCard(
                        contacto = c,
                        onClick = {
                            Toast.makeText(
                                context,
                                "Abriendo detalles de ${c.titulo}",
                                Toast.LENGTH_SHORT
                            ).show()
                            onContactoClick(c)
                        },
                        onToggleFavorito = { onToggleFavorito(c) }
                    )
                }
            } else {
                item {
                    Text(
                        "Aún no has agregado contactos. Usa el botón +.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
fun SectionHeader(texto: String) {
    Text(
        texto,
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.titleSmall
    )
}

@Composable
fun CategoryChip(tipo: TipoAyuda) {
    val label = when (tipo) {
        TipoAyuda.MEDICA -> "Médica"
        TipoAyuda.SEGURIDAD -> "Seguridad"
        TipoAyuda.EMOCIONAL -> "Emocional"
    }
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier.padding(start = 8.dp)
    )
}

@Composable
fun ContactoCard(
    contacto: Contacto,
    onClick: () -> Unit,
    onToggleFavorito: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(4.dp),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Icon(Icons.Default.Phone, contentDescription = "Teléfono", modifier = Modifier.size(40.dp))

            Spacer(Modifier.width(16.dp))

            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        contacto.titulo,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    CategoryChip(contacto.tipo)
                }
                Spacer(Modifier.height(4.dp))
                Text("Tel: ${contacto.numero}")
                Spacer(Modifier.height(4.dp))
                Text(contacto.descripcion, style = MaterialTheme.typography.bodySmall)
            }

            IconButton(onClick = onToggleFavorito) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Favorito",
                    tint = if (contacto.esFavorito)
                        MaterialTheme.colorScheme.secondary
                    else
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.3f)
                )
            }
        }
    }
}

// ----------------------------------------------------------
//                 PANTALLA DE LLAMADA
// ----------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallScreen(
    contacto: Contacto,
    esUsuario: Boolean,
    onBack: () -> Unit,
    onEditar: (Contacto) -> Unit,
    onEliminar: (Contacto) -> Unit
) {
    val ctx = LocalContext.current

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("Simulación de llamada") },
                navigationIcon = {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Volver",
                        modifier = Modifier
                            .padding(start = 16.dp)
                            .clickable { onBack() }
                    )
                }
            )
        }
    ) { padding ->

        Column(
            Modifier
                .padding(padding)
                .padding(24.dp)
                .fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                contacto.titulo,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.headlineSmall
            )
            Spacer(Modifier.height(8.dp))
            Text("Tel: ${contacto.numero}")
            Spacer(Modifier.height(16.dp))
            Text(contacto.descripcion)
            Spacer(Modifier.height(32.dp))

            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contacto.numero}"))
                    ctx.startActivity(intent)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Phone, contentDescription = "Llamar")
                Spacer(Modifier.width(8.dp))
                Text("Llamar ahora")
            }

            if (esUsuario) {
                Spacer(Modifier.height(24.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = { onEditar(contacto) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Editar contacto")
                    }
                    Button(
                        onClick = { onEliminar(contacto) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Eliminar")
                    }
                }
            }
        }
    }
}

// ----------------------------------------------------------
//                  AGREGAR / EDITAR CONTACTO
// ----------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddContactScreen(
    onGuardar: (Contacto) -> Unit,
    onCancelar: () -> Unit,
    contactoInicial: Contacto? = null
) {
    val ctx = LocalContext.current

    val esEdicion = contactoInicial != null

    val (titulo, setTitulo) = remember { mutableStateOf(contactoInicial?.titulo ?: "") }
    val (numero, setNumero) = remember { mutableStateOf(contactoInicial?.numero ?: "") }
    val (descripcion, setDescripcion) = remember { mutableStateOf(contactoInicial?.descripcion ?: "") }
    val (tipoSeleccionado, setTipoSeleccionado) = remember {
        mutableStateOf(contactoInicial?.tipo ?: TipoAyuda.MEDICA)
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(if (esEdicion) "Editar contacto" else "Nuevo contacto") },
                navigationIcon = {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "Volver",
                        modifier = Modifier
                            .padding(start = 16.dp)
                            .clickable { onCancelar() }
                    )
                }
            )
        }
    ) { padding ->

        Column(
            Modifier
                .padding(padding)
                .padding(24.dp)
                .fillMaxSize(),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            OutlinedTextField(
                value = titulo,
                onValueChange = setTitulo,
                label = { Text("Nombre del servicio") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = numero,
                onValueChange = setNumero,
                label = { Text("Número de teléfono") },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = descripcion,
                onValueChange = setDescripcion,
                label = { Text("Descripción") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3
            )

            Spacer(Modifier.height(16.dp))

            Text("Tipo de ayuda", modifier = Modifier.fillMaxWidth())

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TipoAyudaOption("Médica", TipoAyuda.MEDICA, tipoSeleccionado, setTipoSeleccionado)
                TipoAyudaOption("Seguridad", TipoAyuda.SEGURIDAD, tipoSeleccionado, setTipoSeleccionado)
                TipoAyudaOption("Emocional", TipoAyuda.EMOCIONAL, tipoSeleccionado, setTipoSeleccionado)
            }

            Spacer(Modifier.height(24.dp))

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        if (titulo.isBlank() || numero.isBlank()) {
                            Toast.makeText(
                                ctx,
                                "Título y número obligatorios",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@Button
                        }

                        val nuevo = if (contactoInicial != null) {
                            contactoInicial.copy(
                                titulo = titulo.trim(),
                                numero = numero.trim(),
                                descripcion = descripcion.trim(),
                                tipo = tipoSeleccionado
                            )
                        } else {
                            Contacto(
                                titulo = titulo.trim(),
                                numero = numero.trim(),
                                descripcion = descripcion.trim(),
                                tipo = tipoSeleccionado
                            )
                        }

                        onGuardar(nuevo)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Guardar")
                }

                Button(
                    onClick = onCancelar,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }
            }
        }
    }
}

// Selector de tipo de ayuda (con weight corregido)
@Composable
fun RowScope.TipoAyudaOption(
    label: String,
    tipo: TipoAyuda,
    seleccionado: TipoAyuda,
    onSeleccionar: (TipoAyuda) -> Unit
) {
    val selected = (tipo == seleccionado)

    Button(
        onClick = { onSeleccionar(tipo) },
        modifier = Modifier.weight(1f),
        enabled = !selected
    ) {
        Text(label)
    }
}

// ----------------------------------------------------------
//                      PREVIEW BÁSICO
// ----------------------------------------------------------

@Preview(showBackground = true)
@Composable
fun PreviewDirectorio() {
    DirectorioContactoCrisisTheme {
        DirectorioCrisisApp(
            contactosPorDefecto = contactosDemo,
            contactosUsuario = emptyList(),
            tipoSeleccionado = null,
            onContactoClick = {},
            onAddClick = {},
            onToggleFavorito = {}
        )
    }
}

