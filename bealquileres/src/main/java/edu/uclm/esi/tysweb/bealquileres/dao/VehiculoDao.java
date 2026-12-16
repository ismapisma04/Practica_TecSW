package edu.uclm.esi.tysweb.bealquileres.dao;

import java.time.Instant;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Vehiculo;
import jakarta.persistence.LockModeType;

public interface VehiculoDao extends JpaRepository<Vehiculo, Long> {

    /**
     * Bicicletas sin municipio, bloqueadas (SELECT ... FOR UPDATE) hasta el final de la
     * transacción: dos compras simultáneas no pueden preasignar la misma (RC-CON-03).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehiculo v where v.municipio is null order by v.id")
    List<Vehiculo> findLibresParaPreasignar(Pageable pageable);

    @Query("select count(v) from Vehiculo v where v.municipio is null")
    long countLibres();

    List<Vehiculo> findByCompraId(String compraId);

    @Query("select v from Vehiculo v where v.municipio.name = :municipio order by v.id")
    List<Vehiculo> findByMunicipio(@Param("municipio") String municipio);

    @Query("select count(v) from Vehiculo v where v.estacion.id = :estacionId")
    long countEnEstacion(@Param("estacionId") Long estacionId);

    /** RN-ALQ-01 / RN-BIC-04: disponibles para alquilar en una estación */
    @Query("""
        select v from Vehiculo v
        where v.estacion.id = :estacionId and v.activo = true and v.alquilada = false
          and v.preasignadoHasta is null
        order by v.bateria desc
        """)
    List<Vehiculo> findDisponibles(@Param("estacionId") Long estacionId);

    /**
     * Retira la bici de la estación SOLO si sigue disponible y con batería suficiente
     * (RN-ALQ-04). Un único UPDATE condicional: si dos ciudadanos la alquilan a la vez,
     * solo uno obtiene 1 (RC-CON-01).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Vehiculo v set v.alquilada = true, v.estacion = null
        where v.id = :id and v.estacion.id = :origenId and v.alquilada = false
          and v.activo = true and v.preasignadoHasta is null and v.bateria >= :bateriaMinima
        """)
    int retirarParaAlquiler(@Param("id") Long id, @Param("origenId") Long origenId,
            @Param("bateriaMinima") double bateriaMinima);

    /** Fin de preasignaciones caducadas (RN-COM-02): las bicis vuelven a estar libres */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Vehiculo v set v.municipio = null, v.compraId = null, v.preasignadoHasta = null
        where v.preasignadoHasta is not null and v.preasignadoHasta < :ahora
        """)
    int liberarPreasignacionesCaducadas(@Param("ahora") Instant ahora);

    /** RN-BIC-03: recarga de las bicis aparcadas en una estación */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
        update Vehiculo v set v.bateria = case when v.bateria + :incremento > 100 then 100.0 else v.bateria + :incremento end
        where v.estacion is not null and v.bateria < 100
        """)
    int recargar(@Param("incremento") double incremento);

    /** Bicis creadas antes de existir la columna "alquilada": null -> false */
    @Modifying
    @Query("update Vehiculo v set v.alquilada = false where v.alquilada is null")
    int normalizarAlquilada();
}
