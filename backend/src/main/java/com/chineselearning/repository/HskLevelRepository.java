package com.chineselearning.repository;

import java.util.List;
import java.util.UUID;
import com.chineselearning.entity.HskLevel;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HskLevelRepository extends JpaRepository<HskLevel, UUID> {
    List<HskLevel> findAllByOrderByLevelNoAsc();
}
