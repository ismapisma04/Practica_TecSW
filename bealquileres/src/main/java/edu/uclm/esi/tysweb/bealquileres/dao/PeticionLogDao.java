package edu.uclm.esi.tysweb.bealquileres.dao;

import org.springframework.data.jpa.repository.JpaRepository;

import edu.uclm.esi.tysweb.bealquileres.model.PeticionLog;

public interface PeticionLogDao extends JpaRepository<PeticionLog, Long> {
}
