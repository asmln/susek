CREATE TABLE project (
                         uid          VARCHAR(64) PRIMARY KEY, -- в uid хранится идентификатор проекта в удобном для человека виде, например ads или notes
                         name         VARCHAR(255) NOT NULL,
                         created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
                         updated_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
                         inactive_at   TIMESTAMPTZ  NULL,
                         deleted_at   TIMESTAMPTZ  NULL,

                         CONSTRAINT project_deleted_at_check CHECK (
                             deleted_at IS NULL OR deleted_at >= created_at
                         )
);

CREATE INDEX project_list_idx
    ON project (created_at DESC, uid)
    WHERE deleted_at IS NULL
      AND inactive_at IS NULL;

CREATE UNIQUE INDEX project_available_name_uidx
    ON project (lower(name))
    WHERE deleted_at IS NULL
      AND inactive_at IS NULL;