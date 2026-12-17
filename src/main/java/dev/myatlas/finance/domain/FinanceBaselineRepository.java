package dev.myatlas.finance.domain;

import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface FinanceBaselineRepository extends JpaRepository<FinanceBaseline, UUID> {

}
