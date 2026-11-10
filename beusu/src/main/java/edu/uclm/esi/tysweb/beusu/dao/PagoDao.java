package edu.uclm.esi.tysweb.beusu.dao;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.beusu.model.Pago;

public interface PagoDao extends JpaRepository<Pago, String> {
}
