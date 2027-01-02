package com.thebetterfit.catalog;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Repository for {@link Exercise} catalog queries.
 */
public interface ExerciseRepository extends JpaRepository<Exercise, UUID> {

	@Override
	@EntityGraph(attributePaths = {"equipment", "secondaryMuscles"})
	List<Exercise> findAll();

	@Override
	@EntityGraph(attributePaths = {"equipment", "secondaryMuscles"})
	Optional<Exercise> findById(UUID id);

	@EntityGraph(attributePaths = {"equipment", "secondaryMuscles"})
	List<Exercise> findAllByOrderByNameAsc();
}
