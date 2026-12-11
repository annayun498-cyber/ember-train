package com.embertrain.repository;

import com.embertrain.entity.PlayerAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PlayerAccountRepository extends JpaRepository<PlayerAccount, String> {
    Optional<PlayerAccount> findByToken(String token);
}
