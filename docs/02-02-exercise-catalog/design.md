# Design 02: Exercise Catalog

## Architecture
Package com.thebetterfit.catalog:
Controller -> ExerciseService -> ExerciseRepository -> PostgreSQL

## Data model
exercises: id uuid PK, name varchar(100) unique not null,
primary_muscle varchar(30) not null, movement varchar(30) not null,
compound boolean not null
exercise_equipment: exercise_id FK, equipment varchar(30), PK(both)
exercise_secondary_muscles: exercise_id FK, muscle varchar(30), PK(both)
Muscle, movement and equipment are Java enums, with matching CHECK constraints.

## Decisions and trade-offs
- Hand-reviewed seed in a Flyway migration: repeatable, no scraping or licensing
  issues. Cost: small catalog, updates need new migrations.
- Enums over lookup tables: simpler and type-safe. Cost: new values need
  code and a migration.
- One row per required equipment item: supports "what can I do with this?"
- Filter in Java: fine for about 40 rows. Move to SQL if it grows.
- Return read-only view records to templates, not entities.

## Functional flow
Request -> login check -> bind filters to enums (400 if invalid)
-> service loads and filters -> view records -> page, or empty state.

## Tasks
1. [ ] V2 migration (tables, constraints), enums, entity, repository
2. [ ] V3 seed: about 40 exercises covering every muscle and movement,
   with bodyweight and dumbbell-only options
3. [ ] ExerciseService filtering and view records; unit tests
4. [ ] Controller, list and detail pages, dashboard link; make
   GlobalExceptionHandler return 400 and 404 for these cases, not 500
5. [ ] Integration tests with Testcontainers: seed, filters, 400, 404, redirect