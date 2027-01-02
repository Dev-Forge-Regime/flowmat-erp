-- What the copy left in FlowMat (docs/data-copy.md): the proof, should a company go back, that nobody wrote its ERP records there since.
-- Empty in a service that took nothing over. The service itself does not read it.
CREATE TABLE flowmat_copy (
    project_id varchar(50) NOT NULL,
    table_name varchar(63) NOT NULL,
    row_count bigint NOT NULL,
    content_sum numeric NOT NULL,
    flowmat_version text NOT NULL,
    copied_at timestamptz NOT NULL,
    PRIMARY KEY (project_id, table_name)
);
