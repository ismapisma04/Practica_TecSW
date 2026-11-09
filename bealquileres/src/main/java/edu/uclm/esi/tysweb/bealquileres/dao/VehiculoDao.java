package edu.uclm.esi.tysweb.bealquileres.dao;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Municipio;
import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;

public interface VehiculoDao extends JpaRepository<Vehiculo, Long> {

    /**
     * Asigna el vehículo SOLO si todavía no tiene municipio (RN-COM-01). Al ser un
     * único UPDATE condicional, MySQL lo serializa: si dos empleados lo intentan a la
     * vez, solo uno obtiene 1 fila actualizada (RC-CON-03, DA-CON-01).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Vehiculo v set v.municipio = :municipio where v.id = :id and v.municipio is null")
    int asignarSiLibre(@Param("id") Long id, @Param("municipio") Municipio municipio);
}
