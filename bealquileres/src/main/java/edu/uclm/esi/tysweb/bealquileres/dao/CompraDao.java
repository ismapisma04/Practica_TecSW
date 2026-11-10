package edu.uclm.esi.tysweb.bealquileres.dao;

import java.time.Instant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.bealquileres.model.Compra;

public interface CompraDao extends JpaRepository<Compra, String> {

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Compra c set c.estado = 'CADUCADA' where c.estado = 'PREASIGNADA' and c.expira < :ahora")
    int caducar(@Param("ahora") Instant ahora);
}
