package going9.laptopgg.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface LaptopSpecEvidenceRepository extends JpaRepository<LaptopSpecEvidence, Long> {
    List<LaptopSpecEvidence> findByLaptopIdOrderByFieldAsc(Long laptopId);

    List<LaptopSpecEvidence> findByLaptopIdInOrderByLaptopIdAscFieldAsc(Collection<Long> laptopIds);
}
