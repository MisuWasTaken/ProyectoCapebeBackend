package com.capebe.operaciones_service.Repository;

import com.capebe.operaciones_service.Entity.TokenCheckin;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Optional;

public interface TokenCheckinRepository extends JpaRepository<TokenCheckin, Long> {
    Optional<TokenCheckin> findByInscripcionId(Long inscripcionId);
    Optional<TokenCheckin> findByHuellaToken(String huellaToken);

    /** Consumo atomico; una segunda validacion devuelve 0. */
    @Modifying
    @Query("update TokenCheckin t set t.utilizadoEn = :ahora " +
           "where t.huellaToken = :huella and t.utilizadoEn is null and t.expiraEn > :ahora")
    int consumir(@Param("huella") String huella, @Param("ahora") OffsetDateTime ahora);
}
