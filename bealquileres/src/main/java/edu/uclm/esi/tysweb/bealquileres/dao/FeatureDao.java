package edu.uclm.esi.tysweb.bealquileres.dao;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Feature;

public interface FeatureDao extends JpaRepository<Feature, String> {

    @Query("""
        select f from Feature f where f.municipio.name = :municipio
          and (:q = '' or lower(concat(coalesce(f.name, ''), ' ', coalesce(f.number, ''))) like lower(concat('%', :q, '%')))
        order by f.name, f.number
        """)
    List<Feature> buscar(@Param("municipio") String municipio, @Param("q") String q, Pageable pageable);

    @Query("select count(f) from Feature f where f.municipio.name = :municipio")
    long countByMunicipio(@Param("municipio") String municipio);
}
