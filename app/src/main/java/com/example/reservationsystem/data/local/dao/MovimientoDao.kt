package com.example.reservationsystem.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.reservationsystem.data.local.entity.MovimientoEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class MovimientoDao {

    @Query("SELECT * FROM movimientos ORDER BY fecha DESC, id DESC")
    abstract fun getAllMovimientos(): Flow<List<MovimientoEntity>>

    @Query("SELECT * FROM movimientos WHERE id = :id LIMIT 1")
    abstract suspend fun getMovimientoById(id: Int): MovimientoEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsert(movimiento: MovimientoEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertTodos(movimientos: List<MovimientoEntity>)

    @Query("DELETE FROM movimientos")
    abstract suspend fun borrarTodos()

    @Transaction
    open suspend fun reemplazarTodos(movimientos: List<MovimientoEntity>) {
        borrarTodos()
        upsertTodos(movimientos)
    }
}