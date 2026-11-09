package edu.uclm.esi.tysweb.beusu.dao;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.beusu.model.PeticionLog;

public interface PeticionLogDao extends JpaRepository<PeticionLog, Long> {
}
