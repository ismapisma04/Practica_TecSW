package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Alquiler;

public interface AlquilerDao extends JpaRepository<Alquiler, Long> {

    boolean existsByEmailCiudadanoAndEstado(String email, String estado);

    Optional<Alquiler> findFirstByEmailCiudadanoOrderByInicioDesc(String email);

    /** Bicis en ruta hacia una estación: ya tienen su hueco reservado */
    @Query("select count(a) from Alquiler a where a.destino.id = :estacionId and a.estado = 'EN_CURSO'")
    long countEnCaminoA(@Param("estacionId") Long estacionId);
}
