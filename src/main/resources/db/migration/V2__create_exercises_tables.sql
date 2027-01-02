CREATE TABLE exercises (
    id             UUID         PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    primary_muscle VARCHAR(30)  NOT NULL,
    movement       VARCHAR(30)  NOT NULL,
    compound       BOOLEAN      NOT NULL,
    CONSTRAINT uq_exercises_name UNIQUE (name),
    CONSTRAINT chk_exercises_primary_muscle CHECK (primary_muscle IN (
        'CHEST', 'BACK', 'SHOULDERS', 'BICEPS', 'TRICEPS',
        'QUADS', 'HAMSTRINGS', 'GLUTES', 'CALVES', 'CORE'
    )),
    CONSTRAINT chk_exercises_movement CHECK (movement IN (
        'HORIZONTAL_PUSH', 'VERTICAL_PUSH', 'HORIZONTAL_PULL', 'VERTICAL_PULL',
        'SQUAT', 'HINGE', 'CORE', 'ISOLATION'
    ))
);

CREATE TABLE exercise_equipment (
    exercise_id UUID        NOT NULL REFERENCES exercises (id) ON DELETE CASCADE,
    equipment   VARCHAR(30) NOT NULL,
    PRIMARY KEY (exercise_id, equipment),
    CONSTRAINT chk_exercise_equipment_equipment CHECK (equipment IN (
        'BARBELL', 'DUMBBELL', 'KETTLEBELL', 'CABLE',
        'MACHINE', 'BENCH', 'PULL_UP_BAR', 'RESISTANCE_BAND'
    ))
);

CREATE TABLE exercise_secondary_muscles (
    exercise_id UUID        NOT NULL REFERENCES exercises (id) ON DELETE CASCADE,
    muscle      VARCHAR(30) NOT NULL,
    PRIMARY KEY (exercise_id, muscle),
    CONSTRAINT chk_exercise_secondary_muscles_muscle CHECK (muscle IN (
        'CHEST', 'BACK', 'SHOULDERS', 'BICEPS', 'TRICEPS',
        'QUADS', 'HAMSTRINGS', 'GLUTES', 'CALVES', 'CORE'
    ))
);
