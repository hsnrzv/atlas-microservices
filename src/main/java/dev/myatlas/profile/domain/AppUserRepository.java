package dev.myatlas.profile.domain;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

	@Query("select u.id from AppUser u where u.issuer = :issuer and u.subject = :subject")
	Optional<UUID> findIdByIssuerAndSubject(String issuer, String subject);

}
