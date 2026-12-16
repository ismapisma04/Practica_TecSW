package edu.uclm.esi.tysweb.beusu.dao;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import edu.uclm.esi.tysweb.beusu.model.Pago;
import jakarta.persistence.LockModeType;

public interface PagoDao extends JpaRepository<Pago, String> {

    /**
     * Bloquea el pago (SELECT ... FOR UPDATE) mientras se confirma: si el front y la
     * tarea de reconciliación lo confirman a la vez, solo uno lo procesa (idempotencia).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pago p where p.id = :id")
    Optional<Pago> findByIdParaActualizar(@Param("id") String id);

    /** Pagos aún pendientes creados en la ventana [desde, hasta): candidatos a reconciliar. */
    @Query("""
        select p.id from Pago p
        where p.estado = 'PENDIENTE' and p.paymentIntentId is not null
          and p.creado >= :desde and p.creado < :hasta
        """)
    List<String> pendientesEntre(@Param("desde") Instant desde, @Param("hasta") Instant hasta);
}
