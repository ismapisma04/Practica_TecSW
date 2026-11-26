package edu.uclm.esi.tysweb.beusu.dao;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.beusu.model.Firma;

public interface FirmaDao extends JpaRepository<Firma, String> {
}
