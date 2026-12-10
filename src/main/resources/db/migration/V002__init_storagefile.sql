CREATE TABLE storage_file (
                              uid               UUID         PRIMARY KEY DEFAULT uuidv7(),
                              size              BIGINT       NOT NULL,
                              checksum          VARCHAR(64)  NOT NULL,
                              checksum_alg      VARCHAR(16)  NOT NULL,
                              content_type      VARCHAR(255) NULL,
                              file_name         VARCHAR(32)  NOT NULL,
                              created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
                              updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),

                              CONSTRAINT storage_file_size_check
                                  CHECK (size >= 0),

    CONSTRAINT storage_file_checksum_alg_check
        CHECK (checksum_alg IN ('SHA256')),

    CONSTRAINT storage_file_checksum_format_check
        CHECK (checksum ~ '^[0-9a-f]{64}$'),

    CONSTRAINT storage_file_checksum_unique
        UNIQUE (checksum_alg, checksum)
);