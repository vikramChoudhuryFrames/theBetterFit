package com.thebetterfit.catalog;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/**
 * Shared catalog exercise stored in {@code exercises} with required equipment and secondary muscles.
 */
@Entity
@Table(name = "exercises")
public class Exercise {

	@Id
	@GeneratedValue(strategy = GenerationType.UUID)
	private UUID id;

	@Column(name = "name", nullable = false, unique = true, length = 100)
	private String name;

	@Enumerated(EnumType.STRING)
	@Column(name = "primary_muscle", nullable = false, length = 30)
	private Muscle primaryMuscle;

	@Enumerated(EnumType.STRING)
	@Column(name = "movement", nullable = false, length = 30)
	private Movement movement;

	@Column(name = "compound", nullable = false)
	private boolean compound;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "exercise_equipment", joinColumns = @JoinColumn(name = "exercise_id"))
	@Enumerated(EnumType.STRING)
	@Column(name = "equipment", nullable = false, length = 30)
	private Set<Equipment> equipment = EnumSet.noneOf(Equipment.class);

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "exercise_secondary_muscles", joinColumns = @JoinColumn(name = "exercise_id"))
	@Enumerated(EnumType.STRING)
	@Column(name = "muscle", nullable = false, length = 30)
	private Set<Muscle> secondaryMuscles = EnumSet.noneOf(Muscle.class);

	protected Exercise() {
	}

	public Exercise(
			String name,
			Muscle primaryMuscle,
			Movement movement,
			boolean compound,
			Set<Equipment> equipment,
			Set<Muscle> secondaryMuscles) {
		this.name = name;
		this.primaryMuscle = primaryMuscle;
		this.movement = movement;
		this.compound = compound;
		this.equipment = equipment == null || equipment.isEmpty()
				? EnumSet.noneOf(Equipment.class)
				: EnumSet.copyOf(equipment);
		this.secondaryMuscles = secondaryMuscles == null || secondaryMuscles.isEmpty()
				? EnumSet.noneOf(Muscle.class)
				: EnumSet.copyOf(secondaryMuscles);
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public Muscle getPrimaryMuscle() {
		return primaryMuscle;
	}

	public Movement getMovement() {
		return movement;
	}

	public boolean isCompound() {
		return compound;
	}

	public Set<Equipment> getEquipment() {
		return Collections.unmodifiableSet(equipment);
	}

	public Set<Muscle> getSecondaryMuscles() {
		return Collections.unmodifiableSet(secondaryMuscles);
	}
}
