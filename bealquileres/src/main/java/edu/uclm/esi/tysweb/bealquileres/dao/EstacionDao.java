package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Estacion;
import jakarta.persistence.LockModeType;

public interface EstacionDao extends JpaRepository<Estacion, Long> {

    @Query("select e from Estacion e where e.municipio.name = :municipio order by e.nombre")
    List<Estacion> findByMunicipio(@Param("municipio") String municipio);

    boolean existsByFeatureId(String featureId);

    /**
     * Bloquea la fila de la estación mientras se comprueba y se ocupa su capacidad.
     * Así dos operaciones simultáneas no la superan (RC-CON-02, DA-CON-01).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Estacion e where e.id = :id")
    Optional<Estacion> findByIdParaActualizar(@Param("id") Long id);
}
