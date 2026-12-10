CREATE TABLE project_file (
                              uid                 UUID          PRIMARY KEY DEFAULT uuidv7(),
                              project_uid         VARCHAR(64)   NOT NULL,
                              storage_file_uid    UUID          NOT NULL,
                              business_url        VARCHAR(1024) NOT NULL, -- нормализованный бизнес-URL с упорядоченными параметрами, например: getUserImage?id=123
                              file_name           VARCHAR(255)  NOT NULL,
                              cache_control       VARCHAR(255)  NULL,
                              content_disposition VARCHAR(32)   NOT NULL DEFAULT 'INLINE',
                              content_type        VARCHAR(255)  NULL,
                              metadata            JSONB         NOT NULL DEFAULT '{}'::jsonb,
                              revision            INT           NOT NULL DEFAULT 0,
                              created_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
                              updated_at          TIMESTAMPTZ   NOT NULL DEFAULT now(),
                              inactive_at         TIMESTAMPTZ   NULL,
                              deleted_at          TIMESTAMPTZ   NULL,

                              CONSTRAINT project_file_project_fk
                                  FOREIGN KEY (project_uid) REFERENCES project (uid) ON DELETE RESTRICT,

                              CONSTRAINT project_file_storage_file_fk
                                  FOREIGN KEY (storage_file_uid) REFERENCES storage_file (uid) ON DELETE RESTRICT,

                              CONSTRAINT project_file_content_disposition_check
                                  CHECK (content_disposition IN ('INLINE', 'ATTACHMENT')),

                              CONSTRAINT project_file_deleted_at_check
                                  CHECK (deleted_at IS NULL OR deleted_at >= created_at)
);

-- Быстрый поиск активных файлов по проекту
CREATE INDEX project_file_project_uid_idx
    ON project_file (project_uid, created_at DESC)
    WHERE deleted_at IS NULL
    AND inactive_at IS NULL;

-- Быстрый поиск (и при необходимости гарантия уникальности) по бизнес-URL в рамках проекта
CREATE UNIQUE INDEX project_file_project_business_url_uidx
    ON project_file (project_uid, business_url)
    WHERE deleted_at IS NULL
      AND inactive_at IS NULL;