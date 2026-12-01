package com.example.reservationsystem.ui.screens.movimientos

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.reservationsystem.domain.auth.UsuarioSesion
import com.example.reservationsystem.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ComprobanteDialog(
    movimientoId: Int,
    usuario: UsuarioSesion,
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    var cargando by remember { mutableStateOf(true) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    var imagen by remember { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(movimientoId) {
        cargando = true
        mensaje = null
        imagen = null

        try {
            val comprobante = viewModel.cargarComprobante(movimientoId, usuario)

            when {
                comprobante == null ->
                    mensaje = "Este movimiento no tiene comprobante."

                comprobante.tipoContenido.startsWith("image/") -> {
                    val bitmap = withContext(Dispatchers.Default) {
                        BitmapFactory.decodeByteArray(
                            comprobante.bytes,
                            0,
                            comprobante.bytes.size
                        )
                    }

                    if (bitmap == null) {
                        mensaje = "No se pudo mostrar la imagen."
                    } else {
                        imagen = bitmap.asImageBitmap()
                    }
                }

                else ->
                    mensaje = "El comprobante es un archivo " +
                            "${comprobante.tipoContenido} y no se puede previsualizar."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            mensaje = e.message ?: "No se pudo cargar el comprobante."
        } finally {
            cargando = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Comprobante") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cargando) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                imagen?.let { bitmap ->
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Comprobante del movimiento",
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        contentScale = ContentScale.Fit
                    )
                }

                mensaje?.let { Text(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar")
            }
        }
    )
}