package com.example.reservationsystem.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.reservationsystem.domain.model.TipoMovimiento

@Entity(tableName = "movimientos")
data class MovimientoEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val descripcion: String,
    val monto: Double,
    val tipo: TipoMovimiento,
    val fecha: String,
    val rutaComprobante: String? = null,
    val estado: String = "VIGENTE",
    val categoriaId: Long? = null,
    val categoriaNombre: String? = null,
    val reservaId: Long? = null,
    val motivoAnulacion: String? = null
)