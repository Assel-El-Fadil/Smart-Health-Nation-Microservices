package com.g4.macertsoc.persistance.depot;

import com.g4.macertsoc.persistance.entite.SourceAutorisee;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SourceAutoriseeDepot extends JpaRepository<SourceAutorisee, Long> {

    Optional<SourceAutorisee> findByService(String service);

    List<SourceAutorisee> findAllByOrderByGroupeAscServiceAsc();
}

