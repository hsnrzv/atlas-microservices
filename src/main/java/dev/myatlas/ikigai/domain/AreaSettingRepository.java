package dev.myatlas.ikigai.domain;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

import dev.myatlas.ikigai.IkigaiAreaKey;

public interface AreaSettingRepository extends JpaRepository<AreaSetting, AreaSetting.Key> {

	List<AreaSetting> findByOwnerIdOrderBySortOrderAscAreaKeyAsc(UUID ownerId);

	Optional<AreaSetting> findByOwnerIdAndAreaKey(UUID ownerId, IkigaiAreaKey areaKey);

}
