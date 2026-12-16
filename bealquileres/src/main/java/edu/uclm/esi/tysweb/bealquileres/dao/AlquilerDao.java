package edu.uclm.esi.tysweb.bealquileres.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;

public interface AlquilerDao extends JpaRepository<Alquiler, Long> {

    /** RN-ALQ-02: abiertoPor no es null mientras el alquiler esté EN_CURSO o EXCEDIDO */
    boolean existsByAbiertoPor(String email);

    Optional<Alquiler> findFirstByEmailCiudadanoOrderByInicioDesc(String email);

    /** Bicis en ruta hacia una estación: ya tienen su hueco reservado */
    @Query("select count(a) from Alquiler a where a.destino.id = :estacionId and a.estado <> 'DEVUELTO'")
    long countEnCaminoA(@Param("estacionId") Long estacionId);

    /** RN-ALQ-06: los alquileres en curso que empezaron antes del límite pasan a EXCEDIDO */
    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Alquiler a set a.estado = 'EXCEDIDO' where a.estado = 'EN_CURSO' and a.inicio < :limite")
    int marcarExcedidos(@Param("limite") Instant limite);

    @Query("select a from Alquiler a where a.estado = 'EXCEDIDO' and a.avisoExcedido is null")
    List<Alquiler> excedidosSinAviso();

    @Transactional
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Alquiler a set a.avisoExcedido = :cuando where a.id = :id")
    int marcarAvisado(@Param("id") Long id, @Param("cuando") Instant cuando);
}
