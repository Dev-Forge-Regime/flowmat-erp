-- The few of FlowMat's tables its tests write to, for the made-up FlowMat. Not part of the service.
CREATE SCHEMA flowmat;

CREATE TABLE flowmat.users (
    user_id varchar(50) PRIMARY KEY,
    user_name varchar(100),
    user_email varchar(200),
    user_pwd varchar(200),
    user_birth date,
    user_tel varchar(50),
    master_data boolean NOT NULL DEFAULT false
);

CREATE TABLE flowmat.project (
    project_id varchar(50) PRIMARY KEY,
    project_name varchar(200),
    owner_id varchar(50) NOT NULL,
    time_zone varchar(100) NOT NULL DEFAULT 'Asia/Seoul',
    time_zone_version bigint NOT NULL DEFAULT 0,
    organization_id varchar(50),
    erp boolean NOT NULL DEFAULT true,
    mes boolean NOT NULL DEFAULT true,
    flow boolean NOT NULL DEFAULT true,
    edition_version bigint NOT NULL DEFAULT 0,
    deleted_yn char(1) NOT NULL DEFAULT 'N',
    created_at timestamptz NOT NULL DEFAULT clock_timestamp()
);

CREATE TABLE flowmat.project_member (
    project_member_id varchar(50) PRIMARY KEY,
    project_id varchar(50) NOT NULL,
    user_id varchar(50) NOT NULL,
    project_role varchar(20) NOT NULL,
    member_status varchar(20) NOT NULL DEFAULT 'active',
    invited_by varchar(50),
    joined_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp()
);

CREATE TABLE flowmat.notification (
    nfc_id varchar(50) PRIMARY KEY,
    user_id varchar(50) NOT NULL,
    project_id varchar(50),
    nfc_type varchar(50),
    nfc_title varchar(200),
    nfc_body text,
    ref_type varchar(50),
    ref_id varchar(50),
    dedupe_key varchar(200),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp()
);

-- FlowMat makes the owner a member when it makes the project.
CREATE FUNCTION flowmat.owner_is_a_member() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO flowmat.project_member (project_member_id, project_id, user_id, project_role)
    VALUES ('own-' || NEW.project_id, NEW.project_id, NEW.owner_id, 'owner') ON CONFLICT DO NOTHING;
    RETURN NEW;
END $$;
CREATE TRIGGER owner_is_a_member AFTER INSERT ON flowmat.project FOR EACH ROW EXECUTE FUNCTION flowmat.owner_is_a_member();

INSERT INTO flowmat.users (user_id, user_name, user_email, user_pwd, user_birth, user_tel, master_data)
VALUES ('demo-owner', 'Demo Owner', 'demo-owner@flowmat.local', '-', '1990-01-01', '010-0000-0000', true);
INSERT INTO flowmat.project (project_id, project_name, owner_id, organization_id)
VALUES ('prj_demo_main', 'Demo Manufacturing Project', 'demo-owner', 'org-demo');

INSERT INTO public.item (item_id, project_id, item_code, item_name, resource_category, item_status, unit, cost_calc_type, created_by, updated_by)
VALUES ('itm_demo_mix_output', 'prj_demo_main', 'DEMO-MAT-001', 'Demo Material', 'material', 'active', 'kg', 'per_quantity', 'demo-owner', 'demo-owner');
