--
-- PostgreSQL database dump
--

\restrict 5ONxSmOqxfivBLFIivHSQgzOKa0tfkA75b0Ksi9wu79T6JWYV35M2BJtWGKhXCl

-- Dumped from database version 17.11
-- Dumped by pg_dump version 17.11

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- Name: admin_event_entity; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.admin_event_entity (
    id character varying(36) NOT NULL,
    admin_event_time bigint,
    realm_id character varying(255),
    operation_type character varying(255),
    auth_realm_id character varying(255),
    auth_client_id character varying(255),
    auth_user_id character varying(255),
    ip_address character varying(255),
    resource_path character varying(2550),
    representation text,
    error character varying(255),
    resource_type character varying(64),
    details_json text
);


--
-- Name: associated_policy; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.associated_policy (
    policy_id character varying(36) NOT NULL,
    associated_policy_id character varying(36) NOT NULL
);


--
-- Name: authentication_execution; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.authentication_execution (
    id character varying(36) NOT NULL,
    alias character varying(255),
    authenticator character varying(36),
    realm_id character varying(36),
    flow_id character varying(36),
    requirement integer,
    priority integer,
    authenticator_flow boolean DEFAULT false NOT NULL,
    auth_flow_id character varying(36),
    auth_config character varying(36)
);


--
-- Name: authentication_flow; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.authentication_flow (
    id character varying(36) NOT NULL,
    alias character varying(255),
    description character varying(255),
    realm_id character varying(36),
    provider_id character varying(36) DEFAULT 'basic-flow'::character varying NOT NULL,
    top_level boolean DEFAULT false NOT NULL,
    built_in boolean DEFAULT false NOT NULL
);


--
-- Name: authenticator_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.authenticator_config (
    id character varying(36) NOT NULL,
    alias character varying(255),
    realm_id character varying(36)
);


--
-- Name: authenticator_config_entry; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.authenticator_config_entry (
    authenticator_id character varying(36) NOT NULL,
    value text,
    name character varying(255) NOT NULL
);


--
-- Name: broker_link; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.broker_link (
    identity_provider character varying(255) NOT NULL,
    storage_provider_id character varying(255),
    realm_id character varying(36) NOT NULL,
    broker_user_id character varying(255),
    broker_username character varying(255),
    token text,
    user_id character varying(255) NOT NULL
);


--
-- Name: client; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client (
    id character varying(36) NOT NULL,
    enabled boolean DEFAULT false NOT NULL,
    full_scope_allowed boolean DEFAULT false NOT NULL,
    client_id character varying(255),
    not_before integer,
    public_client boolean DEFAULT false NOT NULL,
    secret character varying(255),
    base_url character varying(255),
    bearer_only boolean DEFAULT false NOT NULL,
    management_url character varying(255),
    surrogate_auth_required boolean DEFAULT false NOT NULL,
    realm_id character varying(36),
    protocol character varying(255),
    node_rereg_timeout integer DEFAULT 0,
    frontchannel_logout boolean DEFAULT false NOT NULL,
    consent_required boolean DEFAULT false NOT NULL,
    name character varying(255),
    service_accounts_enabled boolean DEFAULT false NOT NULL,
    client_authenticator_type character varying(255),
    root_url character varying(255),
    description character varying(255),
    registration_token character varying(255),
    standard_flow_enabled boolean DEFAULT true NOT NULL,
    implicit_flow_enabled boolean DEFAULT false NOT NULL,
    direct_access_grants_enabled boolean DEFAULT false NOT NULL,
    always_display_in_console boolean DEFAULT false NOT NULL
);


--
-- Name: client_attributes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client_attributes (
    client_id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    value text
);


--
-- Name: client_auth_flow_bindings; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client_auth_flow_bindings (
    client_id character varying(36) NOT NULL,
    flow_id character varying(36),
    binding_name character varying(255) NOT NULL
);


--
-- Name: client_initial_access; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client_initial_access (
    id character varying(36) NOT NULL,
    realm_id character varying(36) NOT NULL,
    "timestamp" integer,
    expiration integer,
    count integer,
    remaining_count integer
);


--
-- Name: client_node_registrations; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client_node_registrations (
    client_id character varying(36) NOT NULL,
    value integer,
    name character varying(255) NOT NULL
);


--
-- Name: client_scope; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client_scope (
    id character varying(36) NOT NULL,
    name character varying(255),
    realm_id character varying(36),
    description character varying(255),
    protocol character varying(255)
);


--
-- Name: client_scope_attributes; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client_scope_attributes (
    scope_id character varying(36) NOT NULL,
    value character varying(2048),
    name character varying(255) NOT NULL
);


--
-- Name: client_scope_client; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client_scope_client (
    client_id character varying(255) NOT NULL,
    scope_id character varying(255) NOT NULL,
    default_scope boolean DEFAULT false NOT NULL
);


--
-- Name: client_scope_role_mapping; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.client_scope_role_mapping (
    scope_id character varying(36) NOT NULL,
    role_id character varying(36) NOT NULL
);


--
-- Name: component; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.component (
    id character varying(36) NOT NULL,
    name character varying(255),
    parent_id character varying(36),
    provider_id character varying(36),
    provider_type character varying(255),
    realm_id character varying(36),
    sub_type character varying(255)
);


--
-- Name: component_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.component_config (
    id character varying(36) NOT NULL,
    component_id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    value text
);


--
-- Name: composite_role; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.composite_role (
    composite character varying(36) NOT NULL,
    child_role character varying(36) NOT NULL
);


--
-- Name: credential; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.credential (
    id character varying(36) NOT NULL,
    salt bytea,
    type character varying(255),
    user_id character varying(36),
    created_date bigint,
    user_label character varying(255),
    secret_data text,
    credential_data text,
    priority integer,
    version integer DEFAULT 0
);


--
-- Name: databasechangelog; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.databasechangelog (
    id character varying(255) NOT NULL,
    author character varying(255) NOT NULL,
    filename character varying(255) NOT NULL,
    dateexecuted timestamp without time zone NOT NULL,
    orderexecuted integer NOT NULL,
    exectype character varying(10) NOT NULL,
    md5sum character varying(35),
    description character varying(255),
    comments character varying(255),
    tag character varying(255),
    liquibase character varying(20),
    contexts character varying(255),
    labels character varying(255),
    deployment_id character varying(10)
);


--
-- Name: databasechangelog_radius_dm; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.databasechangelog_radius_dm (
    id character varying(255) NOT NULL,
    author character varying(255) NOT NULL,
    filename character varying(255) NOT NULL,
    dateexecuted timestamp without time zone NOT NULL,
    orderexecuted integer NOT NULL,
    exectype character varying(10) NOT NULL,
    md5sum character varying(35),
    description character varying(255),
    comments character varying(255),
    tag character varying(255),
    liquibase character varying(20),
    contexts character varying(255),
    labels character varying(255),
    deployment_id character varying(10)
);


--
-- Name: databasechangeloglock; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.databasechangeloglock (
    id integer NOT NULL,
    locked boolean NOT NULL,
    lockgranted timestamp without time zone,
    lockedby character varying(255)
);


--
-- Name: default_client_scope; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.default_client_scope (
    realm_id character varying(36) NOT NULL,
    scope_id character varying(36) NOT NULL,
    default_scope boolean DEFAULT false NOT NULL
);


--
-- Name: event_entity; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.event_entity (
    id character varying(36) NOT NULL,
    client_id character varying(255),
    details_json character varying(2550),
    error character varying(255),
    ip_address character varying(255),
    realm_id character varying(255),
    session_id character varying(255),
    event_time bigint,
    type character varying(255),
    user_id character varying(255),
    details_json_long_value text
);


--
-- Name: fed_user_attribute; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fed_user_attribute (
    id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    user_id character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL,
    storage_provider_id character varying(36),
    value character varying(2024),
    long_value_hash bytea,
    long_value_hash_lower_case bytea,
    long_value text
);


--
-- Name: fed_user_consent; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fed_user_consent (
    id character varying(36) NOT NULL,
    client_id character varying(255),
    user_id character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL,
    storage_provider_id character varying(36),
    created_date bigint,
    last_updated_date bigint,
    client_storage_provider character varying(36),
    external_client_id character varying(255)
);


--
-- Name: fed_user_consent_cl_scope; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fed_user_consent_cl_scope (
    user_consent_id character varying(36) NOT NULL,
    scope_id character varying(36) NOT NULL
);


--
-- Name: fed_user_credential; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fed_user_credential (
    id character varying(36) NOT NULL,
    salt bytea,
    type character varying(255),
    created_date bigint,
    user_id character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL,
    storage_provider_id character varying(36),
    user_label character varying(255),
    secret_data text,
    credential_data text,
    priority integer
);


--
-- Name: fed_user_group_membership; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fed_user_group_membership (
    group_id character varying(36) NOT NULL,
    user_id character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL,
    storage_provider_id character varying(36)
);


--
-- Name: fed_user_required_action; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fed_user_required_action (
    required_action character varying(255) DEFAULT ' '::character varying NOT NULL,
    user_id character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL,
    storage_provider_id character varying(36)
);


--
-- Name: fed_user_role_mapping; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.fed_user_role_mapping (
    role_id character varying(36) NOT NULL,
    user_id character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL,
    storage_provider_id character varying(36)
);


--
-- Name: federated_identity; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.federated_identity (
    identity_provider character varying(255) NOT NULL,
    realm_id character varying(36),
    federated_user_id character varying(255),
    federated_username character varying(255),
    token text,
    user_id character varying(36) NOT NULL
);


--
-- Name: federated_user; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.federated_user (
    id character varying(255) NOT NULL,
    storage_provider_id character varying(255),
    realm_id character varying(36) NOT NULL
);


--
-- Name: group_attribute; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.group_attribute (
    id character varying(36) DEFAULT 'sybase-needs-something-here'::character varying NOT NULL,
    name character varying(255) NOT NULL,
    value character varying(255),
    group_id character varying(36) NOT NULL
);


--
-- Name: group_role_mapping; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.group_role_mapping (
    role_id character varying(36) NOT NULL,
    group_id character varying(36) NOT NULL
);


--
-- Name: identity_provider; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.identity_provider (
    internal_id character varying(36) NOT NULL,
    enabled boolean DEFAULT false NOT NULL,
    provider_alias character varying(255),
    provider_id character varying(255),
    store_token boolean,
    authenticate_by_default boolean,
    realm_id character varying(36),
    add_token_role boolean,
    trust_email boolean,
    first_broker_login_flow_id character varying(36),
    post_broker_login_flow_id character varying(36),
    provider_display_name character varying(255),
    link_only boolean,
    organization_id character varying(255),
    hide_on_login boolean
);


--
-- Name: identity_provider_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.identity_provider_config (
    identity_provider_id character varying(36) NOT NULL,
    value text,
    name character varying(255) NOT NULL
);


--
-- Name: identity_provider_mapper; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.identity_provider_mapper (
    id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    idp_alias character varying(255) NOT NULL,
    idp_mapper_name character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL
);


--
-- Name: idp_mapper_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.idp_mapper_config (
    idp_mapper_id character varying(36) NOT NULL,
    value text,
    name character varying(255) NOT NULL
);


--
-- Name: jgroups_ping; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.jgroups_ping (
    address character varying(200) NOT NULL,
    name character varying(200),
    cluster_name character varying(200) NOT NULL,
    ip character varying(200) NOT NULL,
    coord boolean
);


--
-- Name: keycloak_group; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.keycloak_group (
    id character varying(36) NOT NULL,
    name character varying(255),
    parent_group character varying(36) NOT NULL,
    realm_id character varying(36),
    type integer DEFAULT 0 NOT NULL,
    description character varying(255)
);


--
-- Name: keycloak_role; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.keycloak_role (
    id character varying(36) NOT NULL,
    client_realm_constraint character varying(255),
    client_role boolean DEFAULT false NOT NULL,
    description character varying(255),
    name character varying(255),
    realm_id character varying(255),
    client character varying(36),
    realm character varying(36)
);


--
-- Name: migration_model; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.migration_model (
    id character varying(36) NOT NULL,
    version character varying(36),
    update_time bigint DEFAULT 0 NOT NULL
);


--
-- Name: offline_client_session; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.offline_client_session (
    user_session_id character varying(36) NOT NULL,
    client_id character varying(255) NOT NULL,
    offline_flag character varying(4) NOT NULL,
    "timestamp" integer,
    data text,
    client_storage_provider character varying(36) DEFAULT 'local'::character varying NOT NULL,
    external_client_id character varying(255) DEFAULT 'local'::character varying NOT NULL,
    version integer DEFAULT 0
);


--
-- Name: offline_user_session; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.offline_user_session (
    user_session_id character varying(36) NOT NULL,
    user_id character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL,
    created_on integer NOT NULL,
    offline_flag character varying(4) NOT NULL,
    data text,
    last_session_refresh integer DEFAULT 0 NOT NULL,
    broker_session_id character varying(1024),
    version integer DEFAULT 0,
    remember_me boolean
);


--
-- Name: org; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.org (
    id character varying(255) NOT NULL,
    enabled boolean NOT NULL,
    realm_id character varying(255) NOT NULL,
    group_id character varying(255) NOT NULL,
    name character varying(255) NOT NULL,
    description character varying(4000),
    alias character varying(255) NOT NULL,
    redirect_url character varying(2048)
);


--
-- Name: org_domain; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.org_domain (
    id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    verified boolean NOT NULL,
    org_id character varying(255) NOT NULL
);


--
-- Name: org_invitation; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.org_invitation (
    id character varying(36) NOT NULL,
    organization_id character varying(255) NOT NULL,
    email character varying(255) NOT NULL,
    first_name character varying(255),
    last_name character varying(255),
    created_at integer NOT NULL,
    expires_at integer,
    invite_link character varying(2048)
);


--
-- Name: policy_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.policy_config (
    policy_id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    value text
);


--
-- Name: protocol_mapper; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.protocol_mapper (
    id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    protocol character varying(255) NOT NULL,
    protocol_mapper_name character varying(255) NOT NULL,
    client_id character varying(36),
    client_scope_id character varying(36)
);


--
-- Name: protocol_mapper_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.protocol_mapper_config (
    protocol_mapper_id character varying(36) NOT NULL,
    value text,
    name character varying(255) NOT NULL
);


--
-- Name: radius_dm_client_end_session; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.radius_dm_client_end_session (
    session_id character varying(128) NOT NULL,
    end_cause character varying(256),
    end_date timestamp without time zone NOT NULL,
    modify_date timestamp without time zone NOT NULL
);


--
-- Name: radius_dm_keycloak_end_session; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.radius_dm_keycloak_end_session (
    session_id character varying(128) NOT NULL,
    end_date timestamp without time zone,
    modify_date timestamp without time zone NOT NULL,
    end_status character varying(36),
    end_message character varying(256),
    end_attempts integer DEFAULT 0
);


--
-- Name: radius_dm_session; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.radius_dm_session (
    session_id character varying(128) NOT NULL,
    client_id character varying(36) NOT NULL,
    user_id character varying(36) NOT NULL,
    realm_id character varying(36) NOT NULL,
    keycloak_session_id character varying(36) NOT NULL,
    remote_address character varying(256) NOT NULL,
    user_name character varying(256) NOT NULL,
    nas_port character varying(36),
    nas_port_type character varying(36),
    nas_ip_address character varying(64),
    framed_ip_address character varying(36),
    calling_station_id character varying(36),
    created_date timestamp without time zone NOT NULL,
    secret character varying(36),
    radius_session_id character varying(36),
    modify_date timestamp without time zone NOT NULL,
    called_station_id character varying(36)
);


--
-- Name: realm; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm (
    id character varying(36) NOT NULL,
    access_code_lifespan integer,
    user_action_lifespan integer,
    access_token_lifespan integer,
    account_theme character varying(255),
    admin_theme character varying(255),
    email_theme character varying(255),
    enabled boolean DEFAULT false NOT NULL,
    events_enabled boolean DEFAULT false NOT NULL,
    events_expiration bigint,
    login_theme character varying(255),
    name character varying(255),
    not_before integer,
    password_policy character varying(2550),
    registration_allowed boolean DEFAULT false NOT NULL,
    remember_me boolean DEFAULT false NOT NULL,
    reset_password_allowed boolean DEFAULT false NOT NULL,
    social boolean DEFAULT false NOT NULL,
    ssl_required character varying(255),
    sso_idle_timeout integer,
    sso_max_lifespan integer,
    update_profile_on_soc_login boolean DEFAULT false NOT NULL,
    verify_email boolean DEFAULT false NOT NULL,
    master_admin_client character varying(36),
    login_lifespan integer,
    internationalization_enabled boolean DEFAULT false NOT NULL,
    default_locale character varying(255),
    reg_email_as_username boolean DEFAULT false NOT NULL,
    admin_events_enabled boolean DEFAULT false NOT NULL,
    admin_events_details_enabled boolean DEFAULT false NOT NULL,
    edit_username_allowed boolean DEFAULT false NOT NULL,
    otp_policy_counter integer DEFAULT 0,
    otp_policy_window integer DEFAULT 1,
    otp_policy_period integer DEFAULT 30,
    otp_policy_digits integer DEFAULT 6,
    otp_policy_alg character varying(36) DEFAULT 'HmacSHA1'::character varying,
    otp_policy_type character varying(36) DEFAULT 'totp'::character varying,
    browser_flow character varying(36),
    registration_flow character varying(36),
    direct_grant_flow character varying(36),
    reset_credentials_flow character varying(36),
    client_auth_flow character varying(36),
    offline_session_idle_timeout integer DEFAULT 0,
    revoke_refresh_token boolean DEFAULT false NOT NULL,
    access_token_life_implicit integer DEFAULT 0,
    login_with_email_allowed boolean DEFAULT true NOT NULL,
    duplicate_emails_allowed boolean DEFAULT false NOT NULL,
    docker_auth_flow character varying(36),
    refresh_token_max_reuse integer DEFAULT 0,
    allow_user_managed_access boolean DEFAULT false NOT NULL,
    sso_max_lifespan_remember_me integer DEFAULT 0 NOT NULL,
    sso_idle_timeout_remember_me integer DEFAULT 0 NOT NULL,
    default_role character varying(255)
);


--
-- Name: realm_attribute; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm_attribute (
    name character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL,
    value text
);


--
-- Name: realm_default_groups; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm_default_groups (
    realm_id character varying(36) NOT NULL,
    group_id character varying(36) NOT NULL
);


--
-- Name: realm_enabled_event_types; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm_enabled_event_types (
    realm_id character varying(36) NOT NULL,
    value character varying(255) NOT NULL
);


--
-- Name: realm_events_listeners; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm_events_listeners (
    realm_id character varying(36) NOT NULL,
    value character varying(255) NOT NULL
);


--
-- Name: realm_localizations; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm_localizations (
    realm_id character varying(255) NOT NULL,
    locale character varying(255) NOT NULL,
    texts text NOT NULL
);


--
-- Name: realm_required_credential; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm_required_credential (
    type character varying(255) NOT NULL,
    form_label character varying(255),
    input boolean DEFAULT false NOT NULL,
    secret boolean DEFAULT false NOT NULL,
    realm_id character varying(36) NOT NULL
);


--
-- Name: realm_smtp_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm_smtp_config (
    realm_id character varying(36) NOT NULL,
    value character varying(255),
    name character varying(255) NOT NULL
);


--
-- Name: realm_supported_locales; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.realm_supported_locales (
    realm_id character varying(36) NOT NULL,
    value character varying(255) NOT NULL
);


--
-- Name: redirect_uris; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.redirect_uris (
    client_id character varying(36) NOT NULL,
    value character varying(255) NOT NULL
);


--
-- Name: required_action_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.required_action_config (
    required_action_id character varying(36) NOT NULL,
    value text,
    name character varying(255) NOT NULL
);


--
-- Name: required_action_provider; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.required_action_provider (
    id character varying(36) NOT NULL,
    alias character varying(255),
    name character varying(255),
    realm_id character varying(36),
    enabled boolean DEFAULT false NOT NULL,
    default_action boolean DEFAULT false NOT NULL,
    provider_id character varying(255),
    priority integer
);


--
-- Name: resource_attribute; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_attribute (
    id character varying(36) DEFAULT 'sybase-needs-something-here'::character varying NOT NULL,
    name character varying(255) NOT NULL,
    value character varying(255),
    resource_id character varying(36) NOT NULL
);


--
-- Name: resource_policy; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_policy (
    resource_id character varying(36) NOT NULL,
    policy_id character varying(36) NOT NULL
);


--
-- Name: resource_scope; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_scope (
    resource_id character varying(36) NOT NULL,
    scope_id character varying(36) NOT NULL
);


--
-- Name: resource_server; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_server (
    id character varying(36) NOT NULL,
    allow_rs_remote_mgmt boolean DEFAULT false NOT NULL,
    policy_enforce_mode smallint NOT NULL,
    decision_strategy smallint DEFAULT 1 NOT NULL
);


--
-- Name: resource_server_perm_ticket; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_server_perm_ticket (
    id character varying(36) NOT NULL,
    owner character varying(255) NOT NULL,
    requester character varying(255) NOT NULL,
    created_timestamp bigint NOT NULL,
    granted_timestamp bigint,
    resource_id character varying(36) NOT NULL,
    scope_id character varying(36),
    resource_server_id character varying(36) NOT NULL,
    policy_id character varying(36)
);


--
-- Name: resource_server_policy; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_server_policy (
    id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    description character varying(255),
    type character varying(255) NOT NULL,
    decision_strategy smallint,
    logic smallint,
    resource_server_id character varying(36) NOT NULL,
    owner character varying(255)
);


--
-- Name: resource_server_resource; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_server_resource (
    id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    type character varying(255),
    icon_uri character varying(255),
    owner character varying(255) NOT NULL,
    resource_server_id character varying(36) NOT NULL,
    owner_managed_access boolean DEFAULT false NOT NULL,
    display_name character varying(255)
);


--
-- Name: resource_server_scope; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_server_scope (
    id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    icon_uri character varying(255),
    resource_server_id character varying(36) NOT NULL,
    display_name character varying(255)
);


--
-- Name: resource_uris; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.resource_uris (
    resource_id character varying(36) NOT NULL,
    value character varying(255) NOT NULL
);


--
-- Name: revoked_token; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.revoked_token (
    id character varying(255) NOT NULL,
    expire bigint NOT NULL
);


--
-- Name: role_attribute; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.role_attribute (
    id character varying(36) NOT NULL,
    role_id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    value character varying(255)
);


--
-- Name: scope_mapping; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.scope_mapping (
    client_id character varying(36) NOT NULL,
    role_id character varying(36) NOT NULL
);


--
-- Name: scope_policy; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.scope_policy (
    scope_id character varying(36) NOT NULL,
    policy_id character varying(36) NOT NULL
);


--
-- Name: server_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.server_config (
    server_config_key character varying(255) NOT NULL,
    value text NOT NULL,
    version integer DEFAULT 0
);


--
-- Name: user_attribute; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_attribute (
    name character varying(255) NOT NULL,
    value character varying(255),
    user_id character varying(36) NOT NULL,
    id character varying(36) DEFAULT 'sybase-needs-something-here'::character varying NOT NULL,
    long_value_hash bytea,
    long_value_hash_lower_case bytea,
    long_value text
);


--
-- Name: user_consent; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_consent (
    id character varying(36) NOT NULL,
    client_id character varying(255),
    user_id character varying(36) NOT NULL,
    created_date bigint,
    last_updated_date bigint,
    client_storage_provider character varying(36),
    external_client_id character varying(255)
);


--
-- Name: user_consent_client_scope; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_consent_client_scope (
    user_consent_id character varying(36) NOT NULL,
    scope_id character varying(36) NOT NULL
);


--
-- Name: user_entity; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_entity (
    id character varying(36) NOT NULL,
    email character varying(255),
    email_constraint character varying(255),
    email_verified boolean DEFAULT false NOT NULL,
    enabled boolean DEFAULT false NOT NULL,
    federation_link character varying(255),
    first_name character varying(255),
    last_name character varying(255),
    realm_id character varying(255),
    username character varying(255),
    created_timestamp bigint,
    service_account_client_link character varying(255),
    not_before integer DEFAULT 0 NOT NULL
);


--
-- Name: user_federation_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_federation_config (
    user_federation_provider_id character varying(36) NOT NULL,
    value character varying(255),
    name character varying(255) NOT NULL
);


--
-- Name: user_federation_mapper; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_federation_mapper (
    id character varying(36) NOT NULL,
    name character varying(255) NOT NULL,
    federation_provider_id character varying(36) NOT NULL,
    federation_mapper_type character varying(255) NOT NULL,
    realm_id character varying(36) NOT NULL
);


--
-- Name: user_federation_mapper_config; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_federation_mapper_config (
    user_federation_mapper_id character varying(36) NOT NULL,
    value character varying(255),
    name character varying(255) NOT NULL
);


--
-- Name: user_federation_provider; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_federation_provider (
    id character varying(36) NOT NULL,
    changed_sync_period integer,
    display_name character varying(255),
    full_sync_period integer,
    last_sync integer,
    priority integer,
    provider_name character varying(255),
    realm_id character varying(36)
);


--
-- Name: user_group_membership; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_group_membership (
    group_id character varying(36) NOT NULL,
    user_id character varying(36) NOT NULL,
    membership_type character varying(255) NOT NULL
);


--
-- Name: user_required_action; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_required_action (
    user_id character varying(36) NOT NULL,
    required_action character varying(255) DEFAULT ' '::character varying NOT NULL
);


--
-- Name: user_role_mapping; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.user_role_mapping (
    role_id character varying(255) NOT NULL,
    user_id character varying(36) NOT NULL
);


--
-- Name: web_origins; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.web_origins (
    client_id character varying(36) NOT NULL,
    value character varying(255) NOT NULL
);


--
-- Name: workflow_state; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.workflow_state (
    execution_id character varying(255) NOT NULL,
    resource_id character varying(255) NOT NULL,
    workflow_id character varying(255) NOT NULL,
    resource_type character varying(255),
    scheduled_step_id character varying(255),
    scheduled_step_timestamp bigint
);


--
-- Data for Name: admin_event_entity; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.admin_event_entity (id, admin_event_time, realm_id, operation_type, auth_realm_id, auth_client_id, auth_user_id, ip_address, resource_path, representation, error, resource_type, details_json) FROM stdin;
\.


--
-- Data for Name: associated_policy; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.associated_policy (policy_id, associated_policy_id) FROM stdin;
\.


--
-- Data for Name: authentication_execution; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.authentication_execution (id, alias, authenticator, realm_id, flow_id, requirement, priority, authenticator_flow, auth_flow_id, auth_config) FROM stdin;
997c1a98-dd87-4c05-897e-b9019016a021	\N	auth-cookie	6e7005ce-2363-46d3-a3c3-308d1f95af41	16cefc04-0a62-4f0f-bdfc-54da3cc2f46e	2	10	f	\N	\N
affdcf6d-7b85-4ad9-9f6a-9ee2dd5e0965	\N	auth-spnego	6e7005ce-2363-46d3-a3c3-308d1f95af41	16cefc04-0a62-4f0f-bdfc-54da3cc2f46e	3	20	f	\N	\N
14c399cc-954b-4395-a9d8-5e7dbdd11be4	\N	identity-provider-redirector	6e7005ce-2363-46d3-a3c3-308d1f95af41	16cefc04-0a62-4f0f-bdfc-54da3cc2f46e	2	25	f	\N	\N
a5989c01-3602-49ca-a701-f6e573cbca20	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	16cefc04-0a62-4f0f-bdfc-54da3cc2f46e	2	30	t	17e82812-e389-4d25-985e-f3c6587a5211	\N
a88917a3-44a9-47f3-a9a1-283e219699a0	\N	auth-username-password-form	6e7005ce-2363-46d3-a3c3-308d1f95af41	17e82812-e389-4d25-985e-f3c6587a5211	0	10	f	\N	\N
e396becc-92cb-4e96-8856-b708a2eb0d71	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	17e82812-e389-4d25-985e-f3c6587a5211	1	20	t	ab361544-4bc5-4ce6-bd75-423558f6905b	\N
cc934789-47c7-49a8-a334-440f33404094	\N	conditional-user-configured	6e7005ce-2363-46d3-a3c3-308d1f95af41	ab361544-4bc5-4ce6-bd75-423558f6905b	0	10	f	\N	\N
2bcf8f64-3486-40f0-8c2a-c7993d53c6e4	\N	auth-otp-form	6e7005ce-2363-46d3-a3c3-308d1f95af41	ab361544-4bc5-4ce6-bd75-423558f6905b	0	20	f	\N	\N
37783402-a1d0-43f0-9e2d-8ef5523771f3	\N	direct-grant-validate-username	6e7005ce-2363-46d3-a3c3-308d1f95af41	54933e3d-9145-40b2-a199-033325973fa7	0	10	f	\N	\N
63ce8adb-5d9e-4d0c-8565-af6592b9d2ba	\N	direct-grant-validate-password	6e7005ce-2363-46d3-a3c3-308d1f95af41	54933e3d-9145-40b2-a199-033325973fa7	0	20	f	\N	\N
54f4e219-4315-409f-b71c-618585afb1a7	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	54933e3d-9145-40b2-a199-033325973fa7	1	30	t	73f82339-1559-4f42-b6b4-f39a83add230	\N
0b10ab76-c57b-42cd-ba7c-ebf84c8b4a5d	\N	conditional-user-configured	6e7005ce-2363-46d3-a3c3-308d1f95af41	73f82339-1559-4f42-b6b4-f39a83add230	0	10	f	\N	\N
e4933636-6fe5-4eae-b110-5745bcf46f52	\N	direct-grant-validate-otp	6e7005ce-2363-46d3-a3c3-308d1f95af41	73f82339-1559-4f42-b6b4-f39a83add230	0	20	f	\N	\N
6d9ec488-0723-44fa-a6f6-f0163ad9892b	\N	registration-page-form	6e7005ce-2363-46d3-a3c3-308d1f95af41	e4ab1330-e705-4ecf-97f6-e6b7c6273364	0	10	t	3288559b-71eb-4d16-a5e4-4d5f575faf4f	\N
98fd82ec-2386-4934-8c40-823fd02855e7	\N	registration-user-creation	6e7005ce-2363-46d3-a3c3-308d1f95af41	3288559b-71eb-4d16-a5e4-4d5f575faf4f	0	20	f	\N	\N
08370b70-7e5b-4a27-95de-a5e2c73603af	\N	registration-password-action	6e7005ce-2363-46d3-a3c3-308d1f95af41	3288559b-71eb-4d16-a5e4-4d5f575faf4f	0	50	f	\N	\N
eea2cce9-4bcc-4680-aadc-4d5d4cf25c62	\N	registration-recaptcha-action	6e7005ce-2363-46d3-a3c3-308d1f95af41	3288559b-71eb-4d16-a5e4-4d5f575faf4f	3	60	f	\N	\N
45807b0d-72bb-49c9-9fd1-f48120cdefc3	\N	registration-terms-and-conditions	6e7005ce-2363-46d3-a3c3-308d1f95af41	3288559b-71eb-4d16-a5e4-4d5f575faf4f	3	70	f	\N	\N
c5fc1ab8-d580-49a7-88d2-73676d5d0751	\N	reset-credentials-choose-user	6e7005ce-2363-46d3-a3c3-308d1f95af41	7e067a90-0d56-41cf-a935-4ce1349ada64	0	10	f	\N	\N
e71ecf2c-2d6b-4e44-81f3-4f78e851c81b	\N	reset-credential-email	6e7005ce-2363-46d3-a3c3-308d1f95af41	7e067a90-0d56-41cf-a935-4ce1349ada64	0	20	f	\N	\N
95b82178-012a-4509-bba1-5698aa94a3cf	\N	reset-password	6e7005ce-2363-46d3-a3c3-308d1f95af41	7e067a90-0d56-41cf-a935-4ce1349ada64	0	30	f	\N	\N
69b7d5b7-b84c-4104-9160-7e21fb1de208	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	7e067a90-0d56-41cf-a935-4ce1349ada64	1	40	t	3436373d-b667-4b76-8c3b-23e7ecf05546	\N
9ed5b9ff-3dbc-4db3-89ec-f19bdc2bc3e8	\N	conditional-user-configured	6e7005ce-2363-46d3-a3c3-308d1f95af41	3436373d-b667-4b76-8c3b-23e7ecf05546	0	10	f	\N	\N
d5b2081f-01be-4480-9768-197cf5aa6d53	\N	reset-otp	6e7005ce-2363-46d3-a3c3-308d1f95af41	3436373d-b667-4b76-8c3b-23e7ecf05546	0	20	f	\N	\N
37f5686c-2b1c-49ac-aec8-1f5fba9e722c	\N	client-secret	6e7005ce-2363-46d3-a3c3-308d1f95af41	7e235e25-7fcb-4de1-9a5f-0bed41461c6a	2	10	f	\N	\N
eecaa1f4-2ea4-4976-8d86-98fd388c8664	\N	client-jwt	6e7005ce-2363-46d3-a3c3-308d1f95af41	7e235e25-7fcb-4de1-9a5f-0bed41461c6a	2	20	f	\N	\N
32376cad-d2d0-4d23-bba2-58e592d2fff2	\N	client-secret-jwt	6e7005ce-2363-46d3-a3c3-308d1f95af41	7e235e25-7fcb-4de1-9a5f-0bed41461c6a	2	30	f	\N	\N
5c08a01e-a89b-4de0-9a47-790ea912b217	\N	client-x509	6e7005ce-2363-46d3-a3c3-308d1f95af41	7e235e25-7fcb-4de1-9a5f-0bed41461c6a	2	40	f	\N	\N
7d90d09a-49e9-491f-9ae0-91a9b1ece06f	\N	idp-review-profile	6e7005ce-2363-46d3-a3c3-308d1f95af41	bd420819-c758-40e4-9052-1db3f018a89d	0	10	f	\N	98a5a199-778a-41a0-ad66-856628cb8505
da40d7bc-90cc-4049-bba9-3a9652003dfa	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	bd420819-c758-40e4-9052-1db3f018a89d	0	20	t	cdf74d0e-3eee-4cf2-8304-f421aa1b2e0d	\N
65631f6f-c7ea-49a6-b1c9-b4cdf5feb8bf	\N	idp-create-user-if-unique	6e7005ce-2363-46d3-a3c3-308d1f95af41	cdf74d0e-3eee-4cf2-8304-f421aa1b2e0d	2	10	f	\N	e172b43c-e12e-4fab-bb7a-94503883aceb
da78c966-0502-4f4d-9c3c-75c44571565f	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	cdf74d0e-3eee-4cf2-8304-f421aa1b2e0d	2	20	t	ce2abb14-275b-4658-89d1-611daeff255c	\N
0979c296-877f-457d-a1c7-4a6a1d79f31e	\N	idp-confirm-link	6e7005ce-2363-46d3-a3c3-308d1f95af41	ce2abb14-275b-4658-89d1-611daeff255c	0	10	f	\N	\N
1fa46c01-d187-4047-a159-58e0cf476374	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	ce2abb14-275b-4658-89d1-611daeff255c	0	20	t	461acf9d-1555-47ed-8504-32f6cde112b2	\N
9237439b-0f0e-4d8c-b783-3297f153e675	\N	idp-email-verification	6e7005ce-2363-46d3-a3c3-308d1f95af41	461acf9d-1555-47ed-8504-32f6cde112b2	2	10	f	\N	\N
8750ae71-845a-4b99-8bd1-6a6f62bcbf21	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	461acf9d-1555-47ed-8504-32f6cde112b2	2	20	t	98f5834c-361a-44ed-bc71-b6a1a2faa50b	\N
204c48ca-7c5d-4a37-8dff-729c9a759c63	\N	idp-username-password-form	6e7005ce-2363-46d3-a3c3-308d1f95af41	98f5834c-361a-44ed-bc71-b6a1a2faa50b	0	10	f	\N	\N
b754e5e5-0ccb-44cf-8df9-606ef1a832bd	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	98f5834c-361a-44ed-bc71-b6a1a2faa50b	1	20	t	8979f692-641e-4bcd-ab98-8c637d458363	\N
6109ac5c-003f-4547-9c42-3de73b4c5460	\N	conditional-user-configured	6e7005ce-2363-46d3-a3c3-308d1f95af41	8979f692-641e-4bcd-ab98-8c637d458363	0	10	f	\N	\N
36098570-1314-4b96-aa84-f19edd17d422	\N	auth-otp-form	6e7005ce-2363-46d3-a3c3-308d1f95af41	8979f692-641e-4bcd-ab98-8c637d458363	0	20	f	\N	\N
a93881b9-58f2-445e-b92f-a000e3343f9a	\N	http-basic-authenticator	6e7005ce-2363-46d3-a3c3-308d1f95af41	79e353de-355e-403e-b9b0-403ac0df36c3	0	10	f	\N	\N
8a38dc0f-bfe6-430e-b411-c1ea9145a16f	\N	docker-http-basic-authenticator	6e7005ce-2363-46d3-a3c3-308d1f95af41	0a00994e-9410-4841-b20e-64794235e507	0	10	f	\N	\N
f14f986f-5480-47e7-b0f4-7eedfaee5e56	\N	idp-email-verification	Radius-Realm-example	c35ad49d-01c8-4607-8b5b-744d78ace386	2	10	f	\N	\N
45191092-0e2e-4695-8f7b-e5ee6cfa06e8	\N	\N	Radius-Realm-example	c35ad49d-01c8-4607-8b5b-744d78ace386	2	20	t	787a1aef-ca6d-4b45-90ba-6faf3252257a	\N
20f51f9a-2223-4677-92c8-1c0de330e669	\N	conditional-user-configured	Radius-Realm-example	3dbf002d-6e96-4b2b-846d-9a0efae32020	0	10	f	\N	\N
2aa49f8e-2f48-435a-95c3-3fcbc0b23f36	\N	auth-otp-form	Radius-Realm-example	3dbf002d-6e96-4b2b-846d-9a0efae32020	0	20	f	\N	\N
26981077-5070-48ed-9281-3a19be92a2b0	\N	conditional-user-configured	Radius-Realm-example	4936c3ba-0b01-4390-86f8-adf86c5ae14e	0	10	f	\N	\N
b1a5aad1-cf4f-49e8-8b45-493d2894e341	\N	direct-grant-validate-otp	Radius-Realm-example	4936c3ba-0b01-4390-86f8-adf86c5ae14e	0	20	f	\N	\N
ac69bdd2-c5ed-4eec-bed8-be849da361e4	\N	conditional-user-configured	Radius-Realm-example	2a78acd3-a52f-4bfd-ba80-5dffe676ee09	0	10	f	\N	\N
5b8a83e7-ad2a-4b54-80d8-779ead19f1ba	\N	auth-otp-form	Radius-Realm-example	2a78acd3-a52f-4bfd-ba80-5dffe676ee09	0	20	f	\N	\N
fb7cd529-9f7b-47be-ae86-9991ecfab946	\N	idp-confirm-link	Radius-Realm-example	67e5d029-912c-4a2f-ba96-118ae40d1450	0	10	f	\N	\N
8cb61371-fd56-4029-8e0f-474f54a05a63	\N	\N	Radius-Realm-example	67e5d029-912c-4a2f-ba96-118ae40d1450	0	20	t	c35ad49d-01c8-4607-8b5b-744d78ace386	\N
af161f09-217d-4f1c-9fd2-12d119952755	\N	conditional-user-configured	Radius-Realm-example	38de5ebb-f0e6-435e-8c19-d24a2e5f53e7	0	10	f	\N	\N
00391de8-7f8c-4063-90af-65b58d26f346	\N	reset-otp	Radius-Realm-example	38de5ebb-f0e6-435e-8c19-d24a2e5f53e7	0	20	f	\N	\N
69127d63-7b36-40e6-8aa2-9acb26bce6e6	\N	idp-create-user-if-unique	Radius-Realm-example	a1584299-8e95-4952-8165-69f899789181	2	10	f	\N	14e110bc-8994-4074-9c8c-7714b72cd859
589c4767-3d44-4ef0-b737-4d79fff34aaa	\N	\N	Radius-Realm-example	a1584299-8e95-4952-8165-69f899789181	2	20	t	67e5d029-912c-4a2f-ba96-118ae40d1450	\N
7c8ea66a-56fb-43e4-abe8-a82676ba2833	\N	idp-username-password-form	Radius-Realm-example	787a1aef-ca6d-4b45-90ba-6faf3252257a	0	10	f	\N	\N
192683d5-4dd6-4a25-bd7c-5fdd419cac44	\N	\N	Radius-Realm-example	787a1aef-ca6d-4b45-90ba-6faf3252257a	1	20	t	2a78acd3-a52f-4bfd-ba80-5dffe676ee09	\N
8fd92cad-bc35-4ef2-8af5-3f50838db411	\N	auth-cookie	Radius-Realm-example	ab00829e-254e-429f-9277-3d5e068eda96	2	10	f	\N	\N
0c9fa87b-1b8a-40d8-9c28-15d48c54ade7	\N	auth-spnego	Radius-Realm-example	ab00829e-254e-429f-9277-3d5e068eda96	3	20	f	\N	\N
1c28e73b-c75a-4bdc-9154-87864c4c04a8	\N	identity-provider-redirector	Radius-Realm-example	ab00829e-254e-429f-9277-3d5e068eda96	2	25	f	\N	\N
47cdf583-5690-47ba-bea2-ad4a46e08969	\N	\N	Radius-Realm-example	ab00829e-254e-429f-9277-3d5e068eda96	2	30	t	c00eaad1-ed29-476e-8f63-cd6dd54e759c	\N
135f74f6-fc7c-4b0d-bc24-e0dbc235d2d8	\N	client-secret	Radius-Realm-example	7f01b0e6-54af-4037-93db-d1212c56c75d	2	10	f	\N	\N
f8969402-c4fc-4d12-a5b9-92823de74119	\N	client-jwt	Radius-Realm-example	7f01b0e6-54af-4037-93db-d1212c56c75d	2	20	f	\N	\N
8f8cf070-85b1-4a02-8d31-3ead20035f53	\N	client-secret-jwt	Radius-Realm-example	7f01b0e6-54af-4037-93db-d1212c56c75d	2	30	f	\N	\N
7ce83ac9-b909-4d72-9e1a-d9250f99fdc1	\N	client-x509	Radius-Realm-example	7f01b0e6-54af-4037-93db-d1212c56c75d	2	40	f	\N	\N
0591eecd-04a2-4509-882c-47d5d27a3a9e	\N	direct-grant-validate-username	Radius-Realm-example	c60ae50e-e5e5-443f-aa2e-27ac4b41bfad	0	10	f	\N	\N
03def618-95ad-4e25-aae1-4b4c5bf44052	\N	direct-grant-validate-password	Radius-Realm-example	c60ae50e-e5e5-443f-aa2e-27ac4b41bfad	0	20	f	\N	\N
4a262800-efc8-4d26-92f5-bd171a3d219a	\N	\N	Radius-Realm-example	c60ae50e-e5e5-443f-aa2e-27ac4b41bfad	1	30	t	4936c3ba-0b01-4390-86f8-adf86c5ae14e	\N
d6b48c73-5202-4fea-854f-694e0f349752	\N	docker-http-basic-authenticator	Radius-Realm-example	bb634755-d046-4dc8-a915-9436a3626312	0	10	f	\N	\N
4c537b0e-63a4-4fbb-b8af-08080ffc2a82	\N	idp-review-profile	Radius-Realm-example	a89516b8-0952-433a-8f72-a503bb505c60	0	10	f	\N	9a08836b-978b-4aef-a349-7580668f0bd2
6c6369d1-4337-4585-9556-25ab9ef47ce1	\N	\N	Radius-Realm-example	a89516b8-0952-433a-8f72-a503bb505c60	0	20	t	a1584299-8e95-4952-8165-69f899789181	\N
bbb9ac05-5e9b-41b5-ab24-47188ee275d9	\N	auth-username-password-form	Radius-Realm-example	c00eaad1-ed29-476e-8f63-cd6dd54e759c	0	10	f	\N	\N
493acb94-4003-4970-8f4f-1c39d9b793ac	\N	\N	Radius-Realm-example	c00eaad1-ed29-476e-8f63-cd6dd54e759c	1	20	t	3dbf002d-6e96-4b2b-846d-9a0efae32020	\N
b54bd906-9f33-40d1-a8ba-e217acfdfc1d	\N	registration-page-form	Radius-Realm-example	6cca2a92-77c3-4799-a674-5f3b25e190b2	0	10	t	c33dbf3f-2004-430c-b744-165e87cd87b5	\N
c61c0040-5dbf-48db-ae59-c0298f38e95c	\N	registration-user-creation	Radius-Realm-example	c33dbf3f-2004-430c-b744-165e87cd87b5	0	20	f	\N	\N
c55b2a97-5701-4a89-ae91-d01ea884b815	\N	registration-password-action	Radius-Realm-example	c33dbf3f-2004-430c-b744-165e87cd87b5	0	50	f	\N	\N
3d2bb473-81bc-4296-8d9e-ca82c53a5614	\N	registration-recaptcha-action	Radius-Realm-example	c33dbf3f-2004-430c-b744-165e87cd87b5	3	60	f	\N	\N
43b92588-1e82-4666-85d8-f371fd5e73d7	\N	reset-credentials-choose-user	Radius-Realm-example	d1681f1c-e954-4f10-beb4-cdedf0715291	0	10	f	\N	\N
9519bfc3-af4a-4360-9b90-e94716881f65	\N	reset-credential-email	Radius-Realm-example	d1681f1c-e954-4f10-beb4-cdedf0715291	0	20	f	\N	\N
51e352ef-9ef3-45ca-b93f-f0e439bd4a5a	\N	reset-password	Radius-Realm-example	d1681f1c-e954-4f10-beb4-cdedf0715291	0	30	f	\N	\N
4a192fde-f5d7-47d5-b72f-fe6cdfa68304	\N	\N	Radius-Realm-example	d1681f1c-e954-4f10-beb4-cdedf0715291	1	40	t	38de5ebb-f0e6-435e-8c19-d24a2e5f53e7	\N
65064631-9ff2-4503-b91d-a53e73f10d29	\N	http-basic-authenticator	Radius-Realm-example	8dd2f53f-db48-412b-8a2d-f9cf4e55df8d	0	10	f	\N	\N
\.


--
-- Data for Name: authentication_flow; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.authentication_flow (id, alias, description, realm_id, provider_id, top_level, built_in) FROM stdin;
16cefc04-0a62-4f0f-bdfc-54da3cc2f46e	browser	browser based authentication	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	t	t
17e82812-e389-4d25-985e-f3c6587a5211	forms	Username, password, otp and other auth forms.	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
ab361544-4bc5-4ce6-bd75-423558f6905b	Browser - Conditional OTP	Flow to determine if the OTP is required for the authentication	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
54933e3d-9145-40b2-a199-033325973fa7	direct grant	OpenID Connect Resource Owner Grant	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	t	t
73f82339-1559-4f42-b6b4-f39a83add230	Direct Grant - Conditional OTP	Flow to determine if the OTP is required for the authentication	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
e4ab1330-e705-4ecf-97f6-e6b7c6273364	registration	registration flow	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	t	t
3288559b-71eb-4d16-a5e4-4d5f575faf4f	registration form	registration form	6e7005ce-2363-46d3-a3c3-308d1f95af41	form-flow	f	t
7e067a90-0d56-41cf-a935-4ce1349ada64	reset credentials	Reset credentials for a user if they forgot their password or something	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	t	t
3436373d-b667-4b76-8c3b-23e7ecf05546	Reset - Conditional OTP	Flow to determine if the OTP should be reset or not. Set to REQUIRED to force.	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
7e235e25-7fcb-4de1-9a5f-0bed41461c6a	clients	Base authentication for clients	6e7005ce-2363-46d3-a3c3-308d1f95af41	client-flow	t	t
bd420819-c758-40e4-9052-1db3f018a89d	first broker login	Actions taken after first broker login with identity provider account, which is not yet linked to any Keycloak account	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	t	t
cdf74d0e-3eee-4cf2-8304-f421aa1b2e0d	User creation or linking	Flow for the existing/non-existing user alternatives	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
ce2abb14-275b-4658-89d1-611daeff255c	Handle Existing Account	Handle what to do if there is existing account with same email/username like authenticated identity provider	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
461acf9d-1555-47ed-8504-32f6cde112b2	Account verification options	Method with which to verity the existing account	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
98f5834c-361a-44ed-bc71-b6a1a2faa50b	Verify Existing Account by Re-authentication	Reauthentication of existing account	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
8979f692-641e-4bcd-ab98-8c637d458363	First broker login - Conditional OTP	Flow to determine if the OTP is required for the authentication	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	f	t
79e353de-355e-403e-b9b0-403ac0df36c3	saml ecp	SAML ECP Profile Authentication Flow	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	t	t
0a00994e-9410-4841-b20e-64794235e507	docker auth	Used by Docker clients to authenticate against the IDP	6e7005ce-2363-46d3-a3c3-308d1f95af41	basic-flow	t	t
c35ad49d-01c8-4607-8b5b-744d78ace386	Account verification options	Method with which to verity the existing account	Radius-Realm-example	basic-flow	f	t
3dbf002d-6e96-4b2b-846d-9a0efae32020	Browser - Conditional OTP	Flow to determine if the OTP is required for the authentication	Radius-Realm-example	basic-flow	f	t
4936c3ba-0b01-4390-86f8-adf86c5ae14e	Direct Grant - Conditional OTP	Flow to determine if the OTP is required for the authentication	Radius-Realm-example	basic-flow	f	t
2a78acd3-a52f-4bfd-ba80-5dffe676ee09	First broker login - Conditional OTP	Flow to determine if the OTP is required for the authentication	Radius-Realm-example	basic-flow	f	t
67e5d029-912c-4a2f-ba96-118ae40d1450	Handle Existing Account	Handle what to do if there is existing account with same email/username like authenticated identity provider	Radius-Realm-example	basic-flow	f	t
38de5ebb-f0e6-435e-8c19-d24a2e5f53e7	Reset - Conditional OTP	Flow to determine if the OTP should be reset or not. Set to REQUIRED to force.	Radius-Realm-example	basic-flow	f	t
a1584299-8e95-4952-8165-69f899789181	User creation or linking	Flow for the existing/non-existing user alternatives	Radius-Realm-example	basic-flow	f	t
787a1aef-ca6d-4b45-90ba-6faf3252257a	Verify Existing Account by Re-authentication	Reauthentication of existing account	Radius-Realm-example	basic-flow	f	t
ab00829e-254e-429f-9277-3d5e068eda96	browser	browser based authentication	Radius-Realm-example	basic-flow	t	t
7f01b0e6-54af-4037-93db-d1212c56c75d	clients	Base authentication for clients	Radius-Realm-example	client-flow	t	t
c60ae50e-e5e5-443f-aa2e-27ac4b41bfad	direct grant	OpenID Connect Resource Owner Grant	Radius-Realm-example	basic-flow	t	t
bb634755-d046-4dc8-a915-9436a3626312	docker auth	Used by Docker clients to authenticate against the IDP	Radius-Realm-example	basic-flow	t	t
a89516b8-0952-433a-8f72-a503bb505c60	first broker login	Actions taken after first broker login with identity provider account, which is not yet linked to any Keycloak account	Radius-Realm-example	basic-flow	t	t
c00eaad1-ed29-476e-8f63-cd6dd54e759c	forms	Username, password, otp and other auth forms.	Radius-Realm-example	basic-flow	f	t
6cca2a92-77c3-4799-a674-5f3b25e190b2	registration	registration flow	Radius-Realm-example	basic-flow	t	t
c33dbf3f-2004-430c-b744-165e87cd87b5	registration form	registration form	Radius-Realm-example	form-flow	f	t
d1681f1c-e954-4f10-beb4-cdedf0715291	reset credentials	Reset credentials for a user if they forgot their password or something	Radius-Realm-example	basic-flow	t	t
8dd2f53f-db48-412b-8a2d-f9cf4e55df8d	saml ecp	SAML ECP Profile Authentication Flow	Radius-Realm-example	basic-flow	t	t
\.


--
-- Data for Name: authenticator_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.authenticator_config (id, alias, realm_id) FROM stdin;
98a5a199-778a-41a0-ad66-856628cb8505	review profile config	6e7005ce-2363-46d3-a3c3-308d1f95af41
e172b43c-e12e-4fab-bb7a-94503883aceb	create unique user config	6e7005ce-2363-46d3-a3c3-308d1f95af41
14e110bc-8994-4074-9c8c-7714b72cd859	create unique user config	Radius-Realm-example
9a08836b-978b-4aef-a349-7580668f0bd2	review profile config	Radius-Realm-example
\.


--
-- Data for Name: authenticator_config_entry; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.authenticator_config_entry (authenticator_id, value, name) FROM stdin;
98a5a199-778a-41a0-ad66-856628cb8505	missing	update.profile.on.first.login
e172b43c-e12e-4fab-bb7a-94503883aceb	false	require.password.update.after.registration
14e110bc-8994-4074-9c8c-7714b72cd859	false	require.password.update.after.registration
9a08836b-978b-4aef-a349-7580668f0bd2	missing	update.profile.on.first.login
\.


--
-- Data for Name: broker_link; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.broker_link (identity_provider, storage_provider_id, realm_id, broker_user_id, broker_username, token, user_id) FROM stdin;
\.


--
-- Data for Name: client; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client (id, enabled, full_scope_allowed, client_id, not_before, public_client, secret, base_url, bearer_only, management_url, surrogate_auth_required, realm_id, protocol, node_rereg_timeout, frontchannel_logout, consent_required, name, service_accounts_enabled, client_authenticator_type, root_url, description, registration_token, standard_flow_enabled, implicit_flow_enabled, direct_access_grants_enabled, always_display_in_console) FROM stdin;
41ce13ab-ff09-40f9-a3df-ebbfca866235	t	f	master-realm	0	f	\N	\N	t	\N	f	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N	0	f	f	master Realm	f	client-secret	\N	\N	\N	t	f	f	f
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	f	account	0	t	\N	/realms/master/account/	f	\N	f	6e7005ce-2363-46d3-a3c3-308d1f95af41	openid-connect	0	f	f	${client_account}	f	client-secret	${authBaseUrl}	\N	\N	t	f	f	f
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	t	f	account-console	0	t	\N	/realms/master/account/	f	\N	f	6e7005ce-2363-46d3-a3c3-308d1f95af41	openid-connect	0	f	f	${client_account-console}	f	client-secret	${authBaseUrl}	\N	\N	t	f	f	f
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	t	f	broker	0	f	\N	\N	t	\N	f	6e7005ce-2363-46d3-a3c3-308d1f95af41	openid-connect	0	f	f	${client_broker}	f	client-secret	\N	\N	\N	t	f	f	f
00a239e2-8856-449c-a1af-70f41028473f	t	f	Radius-Realm-example-realm	0	f	\N	\N	t	\N	f	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N	0	f	f	Radius-Realm-example Realm	f	client-secret	\N	\N	\N	t	f	f	f
f55c2b51-02b8-4800-96ab-ed7d2281e203	t	f	account	0	f	**********	/realms/Radius-Realm-example/account/	f	\N	f	Radius-Realm-example	openid-connect	0	f	f	${client_account}	f	client-secret	${authBaseUrl}	\N	\N	t	f	f	f
608e9063-aaa1-48e5-881c-c571b91b7d0b	t	f	account-console	0	t	\N	/realms/Radius-Realm-example/account/	f	\N	f	Radius-Realm-example	openid-connect	0	f	f	${client_account-console}	f	client-secret	${authBaseUrl}	\N	\N	t	f	f	f
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	t	f	broker	0	f	**********	\N	f	\N	f	Radius-Realm-example	openid-connect	0	f	f	${client_broker}	f	client-secret	\N	\N	\N	t	f	f	f
fda0b782-e19a-45f0-b99b-83aa08745e6d	t	t	radius	0	f	**********	\N	f	\N	f	Radius-Realm-example	radius-protocol	-1	f	f	\N	f	client-secret	\N	\N	\N	t	f	f	f
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	f	realm-management	0	f	\N	\N	t	\N	f	Radius-Realm-example	openid-connect	0	f	f	${client_realm-management}	f	client-secret	\N	\N	\N	t	f	f	f
05f05787-361c-4835-a2d9-512f09f2fa77	t	t	security-admin-console	0	t	\N	/admin/master/console/	f	\N	f	6e7005ce-2363-46d3-a3c3-308d1f95af41	openid-connect	0	f	f	${client_security-admin-console}	f	client-secret	${authAdminUrl}	\N	\N	t	f	f	f
e683e72c-d172-4ef9-bb81-84bfc55b0d13	t	t	admin-cli	0	t	\N	\N	f	\N	f	6e7005ce-2363-46d3-a3c3-308d1f95af41	openid-connect	0	f	f	${client_admin-cli}	f	client-secret	\N	\N	\N	f	f	t	f
044c4805-aa31-46dc-8c26-ea4f8629ca3b	t	t	security-admin-console	0	t	\N	/admin/Radius-Realm-example/console/	f	\N	f	Radius-Realm-example	openid-connect	0	f	f	${client_security-admin-console}	f	client-secret	${authAdminUrl}	\N	\N	t	f	f	f
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	t	t	admin-cli	0	t	\N	\N	f	\N	f	Radius-Realm-example	openid-connect	0	f	f	${client_admin-cli}	f	client-secret	\N	\N	\N	f	f	t	f
\.


--
-- Data for Name: client_attributes; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client_attributes (client_id, name, value) FROM stdin;
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	post.logout.redirect.uris	+
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	post.logout.redirect.uris	+
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	pkce.code.challenge.method	S256
05f05787-361c-4835-a2d9-512f09f2fa77	post.logout.redirect.uris	+
05f05787-361c-4835-a2d9-512f09f2fa77	pkce.code.challenge.method	S256
f55c2b51-02b8-4800-96ab-ed7d2281e203	post.logout.redirect.uris	+
608e9063-aaa1-48e5-881c-c571b91b7d0b	pkce.code.challenge.method	S256
608e9063-aaa1-48e5-881c-c571b91b7d0b	post.logout.redirect.uris	+
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	post.logout.redirect.uris	+
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	post.logout.redirect.uris	+
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.assertion.signature	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.force.post.binding	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.multivalued.roles	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.encrypt	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.server.signature	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.server.signature.keyinfo.ext	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	exclude.session.state.from.auth.response	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml_force_name_id_format	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.client.signature	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	tls.client.certificate.bound.access.tokens	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.authnstatement	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	display.on.consent.screen	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	saml.onetimeuse.condition	false
fda0b782-e19a-45f0-b99b-83aa08745e6d	post.logout.redirect.uris	+
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	post.logout.redirect.uris	+
044c4805-aa31-46dc-8c26-ea4f8629ca3b	pkce.code.challenge.method	S256
044c4805-aa31-46dc-8c26-ea4f8629ca3b	post.logout.redirect.uris	+
05f05787-361c-4835-a2d9-512f09f2fa77	client.use.lightweight.access.token.enabled	true
e683e72c-d172-4ef9-bb81-84bfc55b0d13	client.use.lightweight.access.token.enabled	true
044c4805-aa31-46dc-8c26-ea4f8629ca3b	client.use.lightweight.access.token.enabled	true
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	client.use.lightweight.access.token.enabled	true
\.


--
-- Data for Name: client_auth_flow_bindings; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client_auth_flow_bindings (client_id, flow_id, binding_name) FROM stdin;
\.


--
-- Data for Name: client_initial_access; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client_initial_access (id, realm_id, "timestamp", expiration, count, remaining_count) FROM stdin;
\.


--
-- Data for Name: client_node_registrations; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client_node_registrations (client_id, value, name) FROM stdin;
\.


--
-- Data for Name: client_scope; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client_scope (id, name, realm_id, description, protocol) FROM stdin;
d545e464-64d6-4401-b088-ab57552be4ab	offline_access	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect built-in scope: offline_access	openid-connect
5def84dc-99ff-4031-8359-8a58f2997101	role_list	6e7005ce-2363-46d3-a3c3-308d1f95af41	SAML role list	saml
50e70fa9-2a0b-4fd8-b82b-99ccc1156683	profile	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect built-in scope: profile	openid-connect
3e610e2f-d455-48d1-b91f-12147fdb33cf	email	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect built-in scope: email	openid-connect
36bd5187-f39b-4241-9cf5-40d387e8f322	address	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect built-in scope: address	openid-connect
5f27eb5f-6456-4b9c-b450-759a1bc7e879	phone	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect built-in scope: phone	openid-connect
dd9164e6-52df-4391-89f2-a82ddc8c4b6f	roles	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect scope for add user roles to the access token	openid-connect
aa7e95db-b721-40a2-a74b-1e8e3bb097e5	web-origins	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect scope for add allowed web origins to the access token	openid-connect
a867207d-79a9-42d3-b9fa-19f1063a1618	microprofile-jwt	6e7005ce-2363-46d3-a3c3-308d1f95af41	Microprofile - JWT built-in scope	openid-connect
fe8a018f-2e48-4fdf-b912-235b25c2d455	acr	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect scope for add acr (authentication context class reference) to the token	openid-connect
4f01781c-eef3-43b0-9bb2-26711ea38ed0	basic	6e7005ce-2363-46d3-a3c3-308d1f95af41	OpenID Connect scope for add all basic claims to the token	openid-connect
70878332-9b2d-44e7-89f8-09ce56a498c8	address	Radius-Realm-example	OpenID Connect built-in scope: address	openid-connect
e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	email	Radius-Realm-example	OpenID Connect built-in scope: email	openid-connect
e66ebaad-421d-4566-9e3c-862917b957e6	microprofile-jwt	Radius-Realm-example	Microprofile - JWT built-in scope	openid-connect
9263b59e-5cb4-4523-800e-3d129dfad9a4	offline_access	Radius-Realm-example	OpenID Connect built-in scope: offline_access	openid-connect
bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	phone	Radius-Realm-example	OpenID Connect built-in scope: phone	openid-connect
40e46c02-05b6-43d1-a704-62bd74214179	profile	Radius-Realm-example	OpenID Connect built-in scope: profile	openid-connect
ed0b4785-bfb0-4535-9db0-281a16e17d34	role_list	Radius-Realm-example	SAML role list	saml
b09914c2-7e7e-4ad2-bf90-ce2f73b25012	roles	Radius-Realm-example	OpenID Connect scope for add user roles to the access token	openid-connect
46a9e16f-5cc9-43af-a96a-17e80e981b27	web-origins	Radius-Realm-example	OpenID Connect scope for add allowed web origins to the access token	openid-connect
5203de48-2dd0-4b68-ab45-c4a9c02b8fc3	acr	Radius-Realm-example	OpenID Connect scope for add acr (authentication context class reference) to the token	openid-connect
647b5ec8-bf56-4dca-8646-c45206953ae5	basic	Radius-Realm-example	OpenID Connect scope for add all basic claims to the token	openid-connect
1cf0cbcd-a060-4c29-98c3-69467e0f5d3f	service_account	6e7005ce-2363-46d3-a3c3-308d1f95af41	Specific scope for a client enabled for service accounts	openid-connect
3ed687ca-4695-4ddc-a56e-7beafe29096e	service_account	Radius-Realm-example	Specific scope for a client enabled for service accounts	openid-connect
\.


--
-- Data for Name: client_scope_attributes; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client_scope_attributes (scope_id, value, name) FROM stdin;
d545e464-64d6-4401-b088-ab57552be4ab	true	display.on.consent.screen
d545e464-64d6-4401-b088-ab57552be4ab	${offlineAccessScopeConsentText}	consent.screen.text
5def84dc-99ff-4031-8359-8a58f2997101	true	display.on.consent.screen
5def84dc-99ff-4031-8359-8a58f2997101	${samlRoleListScopeConsentText}	consent.screen.text
50e70fa9-2a0b-4fd8-b82b-99ccc1156683	true	display.on.consent.screen
50e70fa9-2a0b-4fd8-b82b-99ccc1156683	${profileScopeConsentText}	consent.screen.text
50e70fa9-2a0b-4fd8-b82b-99ccc1156683	true	include.in.token.scope
3e610e2f-d455-48d1-b91f-12147fdb33cf	true	display.on.consent.screen
3e610e2f-d455-48d1-b91f-12147fdb33cf	${emailScopeConsentText}	consent.screen.text
3e610e2f-d455-48d1-b91f-12147fdb33cf	true	include.in.token.scope
36bd5187-f39b-4241-9cf5-40d387e8f322	true	display.on.consent.screen
36bd5187-f39b-4241-9cf5-40d387e8f322	${addressScopeConsentText}	consent.screen.text
36bd5187-f39b-4241-9cf5-40d387e8f322	true	include.in.token.scope
5f27eb5f-6456-4b9c-b450-759a1bc7e879	true	display.on.consent.screen
5f27eb5f-6456-4b9c-b450-759a1bc7e879	${phoneScopeConsentText}	consent.screen.text
5f27eb5f-6456-4b9c-b450-759a1bc7e879	true	include.in.token.scope
dd9164e6-52df-4391-89f2-a82ddc8c4b6f	true	display.on.consent.screen
dd9164e6-52df-4391-89f2-a82ddc8c4b6f	${rolesScopeConsentText}	consent.screen.text
dd9164e6-52df-4391-89f2-a82ddc8c4b6f	false	include.in.token.scope
aa7e95db-b721-40a2-a74b-1e8e3bb097e5	false	display.on.consent.screen
aa7e95db-b721-40a2-a74b-1e8e3bb097e5		consent.screen.text
aa7e95db-b721-40a2-a74b-1e8e3bb097e5	false	include.in.token.scope
a867207d-79a9-42d3-b9fa-19f1063a1618	false	display.on.consent.screen
a867207d-79a9-42d3-b9fa-19f1063a1618	true	include.in.token.scope
fe8a018f-2e48-4fdf-b912-235b25c2d455	false	display.on.consent.screen
fe8a018f-2e48-4fdf-b912-235b25c2d455	false	include.in.token.scope
4f01781c-eef3-43b0-9bb2-26711ea38ed0	false	display.on.consent.screen
4f01781c-eef3-43b0-9bb2-26711ea38ed0	false	include.in.token.scope
70878332-9b2d-44e7-89f8-09ce56a498c8	true	include.in.token.scope
70878332-9b2d-44e7-89f8-09ce56a498c8	true	display.on.consent.screen
70878332-9b2d-44e7-89f8-09ce56a498c8	${addressScopeConsentText}	consent.screen.text
e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	true	include.in.token.scope
e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	true	display.on.consent.screen
e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	${emailScopeConsentText}	consent.screen.text
e66ebaad-421d-4566-9e3c-862917b957e6	true	include.in.token.scope
e66ebaad-421d-4566-9e3c-862917b957e6	false	display.on.consent.screen
9263b59e-5cb4-4523-800e-3d129dfad9a4	${offlineAccessScopeConsentText}	consent.screen.text
9263b59e-5cb4-4523-800e-3d129dfad9a4	true	display.on.consent.screen
bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	true	include.in.token.scope
bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	true	display.on.consent.screen
bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	${phoneScopeConsentText}	consent.screen.text
40e46c02-05b6-43d1-a704-62bd74214179	true	include.in.token.scope
40e46c02-05b6-43d1-a704-62bd74214179	true	display.on.consent.screen
40e46c02-05b6-43d1-a704-62bd74214179	${profileScopeConsentText}	consent.screen.text
ed0b4785-bfb0-4535-9db0-281a16e17d34	${samlRoleListScopeConsentText}	consent.screen.text
ed0b4785-bfb0-4535-9db0-281a16e17d34	true	display.on.consent.screen
b09914c2-7e7e-4ad2-bf90-ce2f73b25012	false	include.in.token.scope
b09914c2-7e7e-4ad2-bf90-ce2f73b25012	true	display.on.consent.screen
b09914c2-7e7e-4ad2-bf90-ce2f73b25012	${rolesScopeConsentText}	consent.screen.text
46a9e16f-5cc9-43af-a96a-17e80e981b27	false	include.in.token.scope
46a9e16f-5cc9-43af-a96a-17e80e981b27	false	display.on.consent.screen
46a9e16f-5cc9-43af-a96a-17e80e981b27		consent.screen.text
5203de48-2dd0-4b68-ab45-c4a9c02b8fc3	false	display.on.consent.screen
5203de48-2dd0-4b68-ab45-c4a9c02b8fc3	false	include.in.token.scope
647b5ec8-bf56-4dca-8646-c45206953ae5	false	display.on.consent.screen
647b5ec8-bf56-4dca-8646-c45206953ae5	false	include.in.token.scope
1cf0cbcd-a060-4c29-98c3-69467e0f5d3f	false	display.on.consent.screen
1cf0cbcd-a060-4c29-98c3-69467e0f5d3f	false	include.in.token.scope
3ed687ca-4695-4ddc-a56e-7beafe29096e	false	display.on.consent.screen
3ed687ca-4695-4ddc-a56e-7beafe29096e	false	include.in.token.scope
\.


--
-- Data for Name: client_scope_client; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client_scope_client (client_id, scope_id, default_scope) FROM stdin;
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	fe8a018f-2e48-4fdf-b912-235b25c2d455	t
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	dd9164e6-52df-4391-89f2-a82ddc8c4b6f	t
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	4f01781c-eef3-43b0-9bb2-26711ea38ed0	t
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	50e70fa9-2a0b-4fd8-b82b-99ccc1156683	t
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	3e610e2f-d455-48d1-b91f-12147fdb33cf	t
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	aa7e95db-b721-40a2-a74b-1e8e3bb097e5	t
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	36bd5187-f39b-4241-9cf5-40d387e8f322	f
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	a867207d-79a9-42d3-b9fa-19f1063a1618	f
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	d545e464-64d6-4401-b088-ab57552be4ab	f
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	5f27eb5f-6456-4b9c-b450-759a1bc7e879	f
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	fe8a018f-2e48-4fdf-b912-235b25c2d455	t
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	dd9164e6-52df-4391-89f2-a82ddc8c4b6f	t
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	4f01781c-eef3-43b0-9bb2-26711ea38ed0	t
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	50e70fa9-2a0b-4fd8-b82b-99ccc1156683	t
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	3e610e2f-d455-48d1-b91f-12147fdb33cf	t
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	aa7e95db-b721-40a2-a74b-1e8e3bb097e5	t
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	36bd5187-f39b-4241-9cf5-40d387e8f322	f
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	a867207d-79a9-42d3-b9fa-19f1063a1618	f
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	d545e464-64d6-4401-b088-ab57552be4ab	f
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	5f27eb5f-6456-4b9c-b450-759a1bc7e879	f
e683e72c-d172-4ef9-bb81-84bfc55b0d13	fe8a018f-2e48-4fdf-b912-235b25c2d455	t
e683e72c-d172-4ef9-bb81-84bfc55b0d13	dd9164e6-52df-4391-89f2-a82ddc8c4b6f	t
e683e72c-d172-4ef9-bb81-84bfc55b0d13	4f01781c-eef3-43b0-9bb2-26711ea38ed0	t
e683e72c-d172-4ef9-bb81-84bfc55b0d13	50e70fa9-2a0b-4fd8-b82b-99ccc1156683	t
e683e72c-d172-4ef9-bb81-84bfc55b0d13	3e610e2f-d455-48d1-b91f-12147fdb33cf	t
e683e72c-d172-4ef9-bb81-84bfc55b0d13	aa7e95db-b721-40a2-a74b-1e8e3bb097e5	t
e683e72c-d172-4ef9-bb81-84bfc55b0d13	36bd5187-f39b-4241-9cf5-40d387e8f322	f
e683e72c-d172-4ef9-bb81-84bfc55b0d13	a867207d-79a9-42d3-b9fa-19f1063a1618	f
e683e72c-d172-4ef9-bb81-84bfc55b0d13	d545e464-64d6-4401-b088-ab57552be4ab	f
e683e72c-d172-4ef9-bb81-84bfc55b0d13	5f27eb5f-6456-4b9c-b450-759a1bc7e879	f
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	fe8a018f-2e48-4fdf-b912-235b25c2d455	t
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	dd9164e6-52df-4391-89f2-a82ddc8c4b6f	t
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	4f01781c-eef3-43b0-9bb2-26711ea38ed0	t
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	50e70fa9-2a0b-4fd8-b82b-99ccc1156683	t
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	3e610e2f-d455-48d1-b91f-12147fdb33cf	t
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	aa7e95db-b721-40a2-a74b-1e8e3bb097e5	t
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	36bd5187-f39b-4241-9cf5-40d387e8f322	f
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	a867207d-79a9-42d3-b9fa-19f1063a1618	f
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	d545e464-64d6-4401-b088-ab57552be4ab	f
7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	5f27eb5f-6456-4b9c-b450-759a1bc7e879	f
41ce13ab-ff09-40f9-a3df-ebbfca866235	fe8a018f-2e48-4fdf-b912-235b25c2d455	t
41ce13ab-ff09-40f9-a3df-ebbfca866235	dd9164e6-52df-4391-89f2-a82ddc8c4b6f	t
41ce13ab-ff09-40f9-a3df-ebbfca866235	4f01781c-eef3-43b0-9bb2-26711ea38ed0	t
41ce13ab-ff09-40f9-a3df-ebbfca866235	50e70fa9-2a0b-4fd8-b82b-99ccc1156683	t
41ce13ab-ff09-40f9-a3df-ebbfca866235	3e610e2f-d455-48d1-b91f-12147fdb33cf	t
41ce13ab-ff09-40f9-a3df-ebbfca866235	aa7e95db-b721-40a2-a74b-1e8e3bb097e5	t
41ce13ab-ff09-40f9-a3df-ebbfca866235	36bd5187-f39b-4241-9cf5-40d387e8f322	f
41ce13ab-ff09-40f9-a3df-ebbfca866235	a867207d-79a9-42d3-b9fa-19f1063a1618	f
41ce13ab-ff09-40f9-a3df-ebbfca866235	d545e464-64d6-4401-b088-ab57552be4ab	f
41ce13ab-ff09-40f9-a3df-ebbfca866235	5f27eb5f-6456-4b9c-b450-759a1bc7e879	f
05f05787-361c-4835-a2d9-512f09f2fa77	fe8a018f-2e48-4fdf-b912-235b25c2d455	t
05f05787-361c-4835-a2d9-512f09f2fa77	dd9164e6-52df-4391-89f2-a82ddc8c4b6f	t
05f05787-361c-4835-a2d9-512f09f2fa77	4f01781c-eef3-43b0-9bb2-26711ea38ed0	t
05f05787-361c-4835-a2d9-512f09f2fa77	50e70fa9-2a0b-4fd8-b82b-99ccc1156683	t
05f05787-361c-4835-a2d9-512f09f2fa77	3e610e2f-d455-48d1-b91f-12147fdb33cf	t
05f05787-361c-4835-a2d9-512f09f2fa77	aa7e95db-b721-40a2-a74b-1e8e3bb097e5	t
05f05787-361c-4835-a2d9-512f09f2fa77	36bd5187-f39b-4241-9cf5-40d387e8f322	f
05f05787-361c-4835-a2d9-512f09f2fa77	a867207d-79a9-42d3-b9fa-19f1063a1618	f
05f05787-361c-4835-a2d9-512f09f2fa77	d545e464-64d6-4401-b088-ab57552be4ab	f
05f05787-361c-4835-a2d9-512f09f2fa77	5f27eb5f-6456-4b9c-b450-759a1bc7e879	f
f55c2b51-02b8-4800-96ab-ed7d2281e203	46a9e16f-5cc9-43af-a96a-17e80e981b27	t
f55c2b51-02b8-4800-96ab-ed7d2281e203	40e46c02-05b6-43d1-a704-62bd74214179	t
f55c2b51-02b8-4800-96ab-ed7d2281e203	b09914c2-7e7e-4ad2-bf90-ce2f73b25012	t
f55c2b51-02b8-4800-96ab-ed7d2281e203	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	t
f55c2b51-02b8-4800-96ab-ed7d2281e203	70878332-9b2d-44e7-89f8-09ce56a498c8	f
f55c2b51-02b8-4800-96ab-ed7d2281e203	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	f
f55c2b51-02b8-4800-96ab-ed7d2281e203	9263b59e-5cb4-4523-800e-3d129dfad9a4	f
f55c2b51-02b8-4800-96ab-ed7d2281e203	e66ebaad-421d-4566-9e3c-862917b957e6	f
608e9063-aaa1-48e5-881c-c571b91b7d0b	46a9e16f-5cc9-43af-a96a-17e80e981b27	t
608e9063-aaa1-48e5-881c-c571b91b7d0b	40e46c02-05b6-43d1-a704-62bd74214179	t
608e9063-aaa1-48e5-881c-c571b91b7d0b	b09914c2-7e7e-4ad2-bf90-ce2f73b25012	t
608e9063-aaa1-48e5-881c-c571b91b7d0b	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	t
608e9063-aaa1-48e5-881c-c571b91b7d0b	70878332-9b2d-44e7-89f8-09ce56a498c8	f
608e9063-aaa1-48e5-881c-c571b91b7d0b	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	f
608e9063-aaa1-48e5-881c-c571b91b7d0b	9263b59e-5cb4-4523-800e-3d129dfad9a4	f
608e9063-aaa1-48e5-881c-c571b91b7d0b	e66ebaad-421d-4566-9e3c-862917b957e6	f
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	46a9e16f-5cc9-43af-a96a-17e80e981b27	t
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	40e46c02-05b6-43d1-a704-62bd74214179	t
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	b09914c2-7e7e-4ad2-bf90-ce2f73b25012	t
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	t
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	70878332-9b2d-44e7-89f8-09ce56a498c8	f
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	f
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	9263b59e-5cb4-4523-800e-3d129dfad9a4	f
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	e66ebaad-421d-4566-9e3c-862917b957e6	f
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	46a9e16f-5cc9-43af-a96a-17e80e981b27	t
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	40e46c02-05b6-43d1-a704-62bd74214179	t
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	b09914c2-7e7e-4ad2-bf90-ce2f73b25012	t
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	t
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	70878332-9b2d-44e7-89f8-09ce56a498c8	f
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	f
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	9263b59e-5cb4-4523-800e-3d129dfad9a4	f
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	e66ebaad-421d-4566-9e3c-862917b957e6	f
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	46a9e16f-5cc9-43af-a96a-17e80e981b27	t
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	40e46c02-05b6-43d1-a704-62bd74214179	t
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	b09914c2-7e7e-4ad2-bf90-ce2f73b25012	t
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	t
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	70878332-9b2d-44e7-89f8-09ce56a498c8	f
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	f
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	9263b59e-5cb4-4523-800e-3d129dfad9a4	f
63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	e66ebaad-421d-4566-9e3c-862917b957e6	f
044c4805-aa31-46dc-8c26-ea4f8629ca3b	46a9e16f-5cc9-43af-a96a-17e80e981b27	t
044c4805-aa31-46dc-8c26-ea4f8629ca3b	40e46c02-05b6-43d1-a704-62bd74214179	t
044c4805-aa31-46dc-8c26-ea4f8629ca3b	b09914c2-7e7e-4ad2-bf90-ce2f73b25012	t
044c4805-aa31-46dc-8c26-ea4f8629ca3b	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	t
044c4805-aa31-46dc-8c26-ea4f8629ca3b	70878332-9b2d-44e7-89f8-09ce56a498c8	f
044c4805-aa31-46dc-8c26-ea4f8629ca3b	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	f
044c4805-aa31-46dc-8c26-ea4f8629ca3b	9263b59e-5cb4-4523-800e-3d129dfad9a4	f
044c4805-aa31-46dc-8c26-ea4f8629ca3b	e66ebaad-421d-4566-9e3c-862917b957e6	f
f55c2b51-02b8-4800-96ab-ed7d2281e203	647b5ec8-bf56-4dca-8646-c45206953ae5	t
608e9063-aaa1-48e5-881c-c571b91b7d0b	647b5ec8-bf56-4dca-8646-c45206953ae5	t
70ba13cb-7f85-4862-a8cc-4e8fa85e6ad8	647b5ec8-bf56-4dca-8646-c45206953ae5	t
eb3d4bfd-a26d-4760-92cd-34b5d18a511e	647b5ec8-bf56-4dca-8646-c45206953ae5	t
044c4805-aa31-46dc-8c26-ea4f8629ca3b	647b5ec8-bf56-4dca-8646-c45206953ae5	t
\.


--
-- Data for Name: client_scope_role_mapping; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.client_scope_role_mapping (scope_id, role_id) FROM stdin;
d545e464-64d6-4401-b088-ab57552be4ab	3088c0b5-3333-4644-ab53-8a9dc2f14bca
9263b59e-5cb4-4523-800e-3d129dfad9a4	a7f44d78-f3f4-446b-acc3-fdf0fabd5d19
\.


--
-- Data for Name: component; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.component (id, name, parent_id, provider_id, provider_type, realm_id, sub_type) FROM stdin;
fdfcce3e-b399-4b7a-8b59-21880f6e1a58	Trusted Hosts	6e7005ce-2363-46d3-a3c3-308d1f95af41	trusted-hosts	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	anonymous
21e1a9e4-1f1d-4e02-97b5-59a97c72409e	Consent Required	6e7005ce-2363-46d3-a3c3-308d1f95af41	consent-required	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	anonymous
1daf16a5-ab38-48c3-9d2c-487e28703b92	Full Scope Disabled	6e7005ce-2363-46d3-a3c3-308d1f95af41	scope	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	anonymous
857ac9fc-9ec2-4b3b-9953-fb6303f202d2	Max Clients Limit	6e7005ce-2363-46d3-a3c3-308d1f95af41	max-clients	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	anonymous
9643f6c2-2776-448c-8eb3-4b04ae81be3a	Allowed Protocol Mapper Types	6e7005ce-2363-46d3-a3c3-308d1f95af41	allowed-protocol-mappers	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	anonymous
8ad3b8d5-1b71-4679-986e-4d5461a1fc05	Allowed Client Scopes	6e7005ce-2363-46d3-a3c3-308d1f95af41	allowed-client-templates	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	anonymous
16e260c4-a0f0-49b7-b262-3ab6f482f297	Allowed Protocol Mapper Types	6e7005ce-2363-46d3-a3c3-308d1f95af41	allowed-protocol-mappers	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	authenticated
d460fc7d-6753-441b-a4a4-841ca3db4320	Allowed Client Scopes	6e7005ce-2363-46d3-a3c3-308d1f95af41	allowed-client-templates	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	authenticated
b3d02a16-d7a1-4372-870a-84ee4f54dcf5	rsa-generated	6e7005ce-2363-46d3-a3c3-308d1f95af41	rsa-generated	org.keycloak.keys.KeyProvider	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N
7a6f4526-fbfe-41fd-945b-cc133a2ff78e	rsa-enc-generated	6e7005ce-2363-46d3-a3c3-308d1f95af41	rsa-enc-generated	org.keycloak.keys.KeyProvider	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N
ea2487af-e4ce-4b54-a756-adc54d6ee109	hmac-generated-hs512	6e7005ce-2363-46d3-a3c3-308d1f95af41	hmac-generated	org.keycloak.keys.KeyProvider	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N
4c0d100a-0d97-4370-9279-4b0d068cd7f3	aes-generated	6e7005ce-2363-46d3-a3c3-308d1f95af41	aes-generated	org.keycloak.keys.KeyProvider	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N
8ce50354-33c1-4973-b7e0-b35a1c382d53	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	declarative-user-profile	org.keycloak.userprofile.UserProfileProvider	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N
dd389030-7560-4a8e-ae2a-3a648b3b2f46	Max Clients Limit	Radius-Realm-example	max-clients	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	Radius-Realm-example	anonymous
f1f3c57b-a463-48c2-96a0-5feb97f4c489	Allowed Client Scopes	Radius-Realm-example	allowed-client-templates	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	Radius-Realm-example	authenticated
aa4345a8-2f1a-46a0-9fcb-1936f1778f15	Trusted Hosts	Radius-Realm-example	trusted-hosts	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	Radius-Realm-example	anonymous
8b62e63b-f6fd-473c-bea3-6405b46d81fd	Full Scope Disabled	Radius-Realm-example	scope	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	Radius-Realm-example	anonymous
f0b3ccb6-4d02-4a09-8a7a-a6e78ace97cd	Allowed Client Scopes	Radius-Realm-example	allowed-client-templates	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	Radius-Realm-example	anonymous
7441984f-19cb-4329-960c-1ec60429c935	Consent Required	Radius-Realm-example	consent-required	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	Radius-Realm-example	anonymous
b846abaa-d67a-4e35-bf66-66eade0d7521	Allowed Protocol Mapper Types	Radius-Realm-example	allowed-protocol-mappers	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	Radius-Realm-example	authenticated
056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	Allowed Protocol Mapper Types	Radius-Realm-example	allowed-protocol-mappers	org.keycloak.services.clientregistration.policy.ClientRegistrationPolicy	Radius-Realm-example	anonymous
f1343178-4c7f-4e17-afad-25993d032ebf	rsa-generated	Radius-Realm-example	rsa-generated	org.keycloak.keys.KeyProvider	Radius-Realm-example	\N
b8b77685-777a-47d1-ae84-195f1fc3a547	hmac-generated	Radius-Realm-example	hmac-generated	org.keycloak.keys.KeyProvider	Radius-Realm-example	\N
044f08e8-8cd7-4dcd-896e-c179d0301778	aes-generated	Radius-Realm-example	aes-generated	org.keycloak.keys.KeyProvider	Radius-Realm-example	\N
221fc064-c69f-4f0d-a599-edb302e70457	\N	Radius-Realm-example	declarative-user-profile	org.keycloak.userprofile.UserProfileProvider	Radius-Realm-example	\N
cdda70c7-f73c-4f73-8332-fabab8595129	hmac-generated-hs512	Radius-Realm-example	hmac-generated	org.keycloak.keys.KeyProvider	Radius-Realm-example	\N
\.


--
-- Data for Name: component_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.component_config (id, component_id, name, value) FROM stdin;
db814976-70aa-4e53-b5af-cea58029c93d	857ac9fc-9ec2-4b3b-9953-fb6303f202d2	max-clients	200
3e2eae44-a7f9-428d-9558-8ed00937edd5	8ad3b8d5-1b71-4679-986e-4d5461a1fc05	allow-default-scopes	true
c098120f-8630-4a4a-b552-58b9f7f28779	d460fc7d-6753-441b-a4a4-841ca3db4320	allow-default-scopes	true
2cfd01e3-b9ac-4d26-b964-c11d93ab4290	fdfcce3e-b399-4b7a-8b59-21880f6e1a58	host-sending-registration-request-must-match	true
0e89f20b-5cf8-4e41-bdcc-9edd1c354776	fdfcce3e-b399-4b7a-8b59-21880f6e1a58	client-uris-must-match	true
d9848f98-95e3-45e7-a4fb-1bc88f2a08b3	16e260c4-a0f0-49b7-b262-3ab6f482f297	allowed-protocol-mapper-types	oidc-full-name-mapper
4b9a0131-6367-43c9-a857-251b3558c7a2	16e260c4-a0f0-49b7-b262-3ab6f482f297	allowed-protocol-mapper-types	oidc-usermodel-attribute-mapper
6dbcba20-3952-4920-ab8b-96fd0a9a2cd2	16e260c4-a0f0-49b7-b262-3ab6f482f297	allowed-protocol-mapper-types	oidc-usermodel-property-mapper
3182b1ff-72dd-413d-a803-9fc83baf96af	16e260c4-a0f0-49b7-b262-3ab6f482f297	allowed-protocol-mapper-types	saml-user-property-mapper
3fddea6e-a2b5-4318-a3a9-6b0de2f0ac37	16e260c4-a0f0-49b7-b262-3ab6f482f297	allowed-protocol-mapper-types	oidc-sha256-pairwise-sub-mapper
96ea8750-bd36-4a98-96c0-543fd7332267	16e260c4-a0f0-49b7-b262-3ab6f482f297	allowed-protocol-mapper-types	saml-role-list-mapper
44ec570c-4e1d-42ca-aca2-304383e5bd83	16e260c4-a0f0-49b7-b262-3ab6f482f297	allowed-protocol-mapper-types	saml-user-attribute-mapper
61b3b4c6-97b3-4844-910d-3b8973bf880a	16e260c4-a0f0-49b7-b262-3ab6f482f297	allowed-protocol-mapper-types	oidc-address-mapper
0e1110d1-d8b3-4b03-93ef-9f6a33b2400c	9643f6c2-2776-448c-8eb3-4b04ae81be3a	allowed-protocol-mapper-types	oidc-usermodel-property-mapper
dd913ab2-df82-47d9-8221-b1e7a5054acd	9643f6c2-2776-448c-8eb3-4b04ae81be3a	allowed-protocol-mapper-types	oidc-address-mapper
43c7ba90-8ab0-466e-ae05-7f4c0c44337a	9643f6c2-2776-448c-8eb3-4b04ae81be3a	allowed-protocol-mapper-types	saml-user-property-mapper
7ebeef16-2a7b-4f79-86a5-c8a408ffe5f3	9643f6c2-2776-448c-8eb3-4b04ae81be3a	allowed-protocol-mapper-types	oidc-sha256-pairwise-sub-mapper
eb07d444-8eca-4051-a777-32c345da7467	9643f6c2-2776-448c-8eb3-4b04ae81be3a	allowed-protocol-mapper-types	saml-user-attribute-mapper
6c873537-7743-4b14-84ee-818e3106c43b	9643f6c2-2776-448c-8eb3-4b04ae81be3a	allowed-protocol-mapper-types	oidc-full-name-mapper
ffc82150-69ba-46bf-b1ef-78cff5384ec8	9643f6c2-2776-448c-8eb3-4b04ae81be3a	allowed-protocol-mapper-types	saml-role-list-mapper
ce466158-5667-4dc0-8695-b4bfa781a82e	9643f6c2-2776-448c-8eb3-4b04ae81be3a	allowed-protocol-mapper-types	oidc-usermodel-attribute-mapper
b8eba114-6267-4123-a55b-2ce7e5b53832	b3d02a16-d7a1-4372-870a-84ee4f54dcf5	keyUse	SIG
df24f01b-d095-4c9d-aff6-4a9335ded31a	b3d02a16-d7a1-4372-870a-84ee4f54dcf5	privateKey	MIIEowIBAAKCAQEAp9Q5+8ltTvTd9s8Zp+2skelelhK0rg6pg9Ld6tAQYhTshbw9XA1hDR0Y1HnuvOWeHwr6K8mpk6L9R3ZInzf04gj1tOF+FgTN1t+Nqi/yJ/hoLYVT0G9OrcrrTF8X2rvn3ini9A2va5dMli0uAVsizNTwNvI7wD/7qr197sZWkD5X4Q1Kc1KtOBTJMSWpg8kdPrbRHOXJDPnapua6eL4Hf6B+c34k8dfbrrVq/Liju8kQaYB8z84hv0DVn67cVU8yhUfZnfRpHmgnYN3/bz9bWUsu6Asyu5jFoEifJEKEj9YHDKXd0eTUaTjlJU5Fg3VJDsoXfoXiYDdi6jXhova+nQIDAQABAoIBAB1mIZcf+JAveE9zBWdDjOqNcxZ+ZdyksGCpeFrZAjmwOSOPLz94D4Ns0KvtxRqdbYa6FUtE2voD//K7/2o2suTClYoPQxdH1af5hrckiXqjetpYg+9cBDAQ/wlkkgjsyCgEdd9zI0LJYO7gsLGnnY+8kGzLn5hkjOkioxQH9eNz45V8ks1AKzd8HLg/7nZEbgZFTmiDKzVwCg+hFXKBOTtMW5YmnGX5sPzI5Zhes0+E6pA8sqPN9dw5cC3k1LIisxomIxI6p23uvg6KCme8vf5O8y1LQqb7aUDtSdMuhJJuOpHzk3kEaU6q6wfihZCN9C07B0tsJgsOL0CsLPFid7ECgYEA2w0jpjS4rUoRc0Y1Qy4BjqOX/MoA2OgPFYwhAYbTSw6VsPGOId1EqT1rFk7GVahcV6+RIyJSahDGk15xoqncnaZzA6owOKBEzqF1pEoykcnEcKfg4XJ5LzCpPMOkXfR6O7zO+EQIJ3rF0rBs7W+W+5XwrgcpyoIt2oqaYRQWsZECgYEAxCNBUjAB5djxsq9ydHUIwkYypM7ugrhGjDoPeDsX6h2HotUUxtToq6q64gcnPqgcR/S81CZ0OhU8k21z3gx8F6cg2URBeUflqAD4eKERrUdSqe5ALtyJQ4JQXf2fx1ACMMe7tF2dYhxDgOiiUQvNHa+5EnHhiD64qdpwO9Bi9k0CgYEAqVHUtoqWHczdBD/Gt/D93yXxO8NhOEjYMA2rDaUL+j6B0s5E0URZ6H/DIPEvOdLz3gulooTLM5VYCV29dMDb+ThKOxD4SS0JQrdnWeDIigxuPa5mk52KssFob8HCcaWiPj7JtPnRW8L42szoxfe1uy7BZaO/1/scOotcnaGLkSECgYANXaGr6h2W/iuqU45nJTqNkp8M4BUcz1XvZF19gfllONHvZLnfus6INEA7+uTPvkD/Hkxn4J72/k98dG766LrkGb2BUMdtblrWEgrcnY1I051sexHgn6Ky+QRlA02KFYewr0u5RM/eybJH7JJzF2zI4xqniR8nW67V1E7lpJO52QKBgD1J6BpQaK994hN2FFyfe6gMOGWRgBgI8IAFuO6ZRJZc1TtrmF687g+Sthu9bQz6B8LiWVYVoc7vNibaf/5zDFvvQjjxSZLx6VVLc9v0Y3tzyN4hYa+HnGBKjZfgp++hbNucHhBFHRbUn4sA3LDwX+Zu9qlqyXV74E/qXDW5KsP3
c00aad83-ec2b-41f8-a038-7fbee0cffb07	b3d02a16-d7a1-4372-870a-84ee4f54dcf5	certificate	MIICmzCCAYMCBgGi1cPzdDANBgkqhkiG9w0BAQsFADARMQ8wDQYDVQQDDAZtYXN0ZXIwHhcNMjcwMTAyMDkzNjU4WhcNMzcwMTAyMDkzODM4WjARMQ8wDQYDVQQDDAZtYXN0ZXIwggEiMA0GCSqGSIb3DQEBAQUAA4IBDwAwggEKAoIBAQCn1Dn7yW1O9N32zxmn7ayR6V6WErSuDqmD0t3q0BBiFOyFvD1cDWENHRjUee685Z4fCvoryamTov1HdkifN/TiCPW04X4WBM3W342qL/In+GgthVPQb06tyutMXxfau+feKeL0Da9rl0yWLS4BWyLM1PA28jvAP/uqvX3uxlaQPlfhDUpzUq04FMkxJamDyR0+ttEc5ckM+dqm5rp4vgd/oH5zfiTx19uutWr8uKO7yRBpgHzPziG/QNWfrtxVTzKFR9md9GkeaCdg3f9vP1tZSy7oCzK7mMWgSJ8kQoSP1gcMpd3R5NRpOOUlTkWDdUkOyhd+heJgN2LqNeGi9r6dAgMBAAEwDQYJKoZIhvcNAQELBQADggEBAFLBTTkYJrqOHThD0NGGREFqBdJ8WgQI9uQN3S+b4lvbRJov4GIDbVTcfOjAskM9kYpApSBRzeLCC12OQVwk2wz6eBVerRjR72etwfd9y3tlXl6Z4EnqlZI9erMSgu/reLHh0SKAFBu40qlz5fqImEp/8/hBLu9tVy5OR7fTtUnjt1PH/zLToez+XxYQHhtAkSMCmT9K/l688ZtRM06zurUk74WTOM91ZAxNz4QUvZe1gSkfvK9JxfV5kH9OHW7WgHwmc4qNtH1hJDe9nx3j38g6glfJTDOQtyK5mFdwryZLM0/ooMWLC8Y421bk3zTjkJUdYvjVcBjrajNEhsnnYTI=
62c5b347-4d3f-4338-bde4-42edf88a5b2d	b3d02a16-d7a1-4372-870a-84ee4f54dcf5	priority	100
375a44d3-15b1-443c-97bb-bf000f0017ed	7a6f4526-fbfe-41fd-945b-cc133a2ff78e	certificate	MIICmzCCAYMCBgGi1cP0AzANBgkqhkiG9w0BAQsFADARMQ8wDQYDVQQDDAZtYXN0ZXIwHhcNMjcwMTAyMDkzNjU4WhcNMzcwMTAyMDkzODM4WjARMQ8wDQYDVQQDDAZtYXN0ZXIwggEiMA0GCSqGSIb3DQEBAQUAA4IBDwAwggEKAoIBAQDfgGI6ZFRftlX/boqy6jvYR7dY0rKthqQ+SY/lwUCIZsPO/Z4Swvf1qjaqK4YPFn54W112Zlj4k9p9DACuo5XG3C+r0trBdI1dwA68NFIu3FolxvJ+yZzA1Nbp78csp8kTmOl7BYhFvm9PkIjMXTAFD/A5shRS1cORV8Ib5xsGazsy1TyTaK7Tw+1QLOsG3Zdy+drqMmQ3jqTWn07LGpNUQZ8zw4C+4CPr1MwfJxtsqlX9BNB82w5NSjngrh2p0drKw0O49NwkAXr/YHUZzSBtl+pZgQI0VuAPtenBQ5OAehWUiH2cB+0r8NxvB1FA8210hd+SZoBzGuS+pEYIKlQ1AgMBAAEwDQYJKoZIhvcNAQELBQADggEBAF7ULAVBwz3C6jvUqD/maCGLz7xNzoNVIOFO8ZxRvlVWx728Dxt+TUbZuUAmBpNN1Y/lA/so21RFN5WGtir568sstreiPj/G5LtbLbv3twlzkPsotSei52pXjS3D9Omz9x7l+J95bC4E3a2ypS6Dl1tjRcedp+iEe8LOVcj8IuRxkQbNdx/rSvdL7UCRsyqNof7DvSuvUfOS8OXNTv+53foOKFStaoa/Z/4i7mFLr2kQlJ50hI2lT1ysV3Ifldt8iFQkPY1tremokVpR0zUQCaN+CBINYQwcwdCfrgZ2fQBT6NlBHvEVhPYPgbIn9vj7JQIXqtQy+vxGnW3hQWPRHjQ=
317ede86-0da4-44b7-a788-1cbce4c9962d	7a6f4526-fbfe-41fd-945b-cc133a2ff78e	algorithm	RSA-OAEP
4f2c1b41-e8e4-46a8-a09a-9107d30f5fd1	7a6f4526-fbfe-41fd-945b-cc133a2ff78e	priority	100
bf74af9c-6835-4361-8927-4a9c2497a428	044f08e8-8cd7-4dcd-896e-c179d0301778	priority	100
a1164e20-91db-441e-8725-0f2fa39f4bc6	044f08e8-8cd7-4dcd-896e-c179d0301778	secret	A0UOz8QzxjZbA3Excndeqg
ce0abff3-f5e3-4c09-8778-5e55589eb4e3	044f08e8-8cd7-4dcd-896e-c179d0301778	kid	fa3697bb-8c9a-4d1e-ac20-99e5186cc214
e7c8875f-20ef-4478-bdeb-0d5e2d3f950c	f0b3ccb6-4d02-4a09-8a7a-a6e78ace97cd	allow-default-scopes	true
fa72da9a-41c3-4211-8f0f-1f2f9b06620e	b846abaa-d67a-4e35-bf66-66eade0d7521	allowed-protocol-mapper-types	oidc-usermodel-attribute-mapper
fa77a9b9-261a-4402-866b-cf975601ae2f	7a6f4526-fbfe-41fd-945b-cc133a2ff78e	privateKey	MIIEowIBAAKCAQEA34BiOmRUX7ZV/26Ksuo72Ee3WNKyrYakPkmP5cFAiGbDzv2eEsL39ao2qiuGDxZ+eFtddmZY+JPafQwArqOVxtwvq9LawXSNXcAOvDRSLtxaJcbyfsmcwNTW6e/HLKfJE5jpewWIRb5vT5CIzF0wBQ/wObIUUtXDkVfCG+cbBms7MtU8k2iu08PtUCzrBt2Xcvna6jJkN46k1p9OyxqTVEGfM8OAvuAj69TMHycbbKpV/QTQfNsOTUo54K4dqdHaysNDuPTcJAF6/2B1Gc0gbZfqWYECNFbgD7XpwUOTgHoVlIh9nAftK/DcbwdRQPNtdIXfkmaAcxrkvqRGCCpUNQIDAQABAoIBAALzXkVrHMVRLfu0doyJxdBjV7pw/P+7YDTkglzHVepi0iJDflWBTxLmZWV1CUZ/84H8kZrT+VCPN0g0T+lkuZVmdt/rS/eLGOyeaV8ferWLs7CkJ29A17aPrQzhKg+UUDoxOTImVjK2uA8M92xPrT1eRPudv1TXXSDBvqk2V+rYM8EtHCPVgm92KEsts6X99D9Z0nXSWcDQTzv9lJxVGj9rqxcGutz4bFANNrCwDQCxF3oZPW+ndc7qRJo/WKrYUsF2/N/Vu7qA5GHUsQz1sGQ9JvFd2b0cv4q4ENpPs6EXao3vvhKceJROuyqycRwnuFzQWBLGLWyM+aoUuGIH5nECgYEA8BnZh66b0D9vh8N3Qmdz6VbOGhaBDKfmyqSvPGK3Z9iw97bY4DQzZgJ/l+PkSr6uzjjVMI8ZpcfIv5CN1blNKnGMa2GRnbMTkl1FD1ywdteiFWEDN6Hj4mMBxkUZ4JzrtnUo90GTQjVZKtzRuIZ8oIjMRS0/lDQ5s3uYc9TbcWUCgYEA7k0ke+EpPgTeoAtWa/5vDvHu6D/ybFt1cKAMyB+TzbTm2w0vvORNAAxMSmW8uGy0Ck+yuUC55i3Vc/yJFknd68eKMVII7/4Xow4meonl9DQLs+zcPo7aahb2LWxn7hOjTmeQUpA+W2NJKPSFzrep/MJojPi7TVXLtkhaFkbuEpECgYAUHtZv3F4KUYaTJfo0gl7gSvnyjbg6y0c37B0TPmKIPUx3Ncdu4nD8N3Fh1SMocFpNxc13yEYp8lgMVZzNMD4bNHDD/uUpBfy54z8KToYrL17R09NlMhfavNlFOD026W+HVsIcFk602aujP+YDRKHlAhG8KlKNpOLA+7aG3muVUQKBgQC6H3B2fSdMNFt5X0GRubkeUCIMLh33OfvhCnDRQbCcg0WoI4V8oEfv2KshlJKw7N42C4eJH5/Sw0urervLt8foJwKtgOhQIgJuLVgqb1g2wwu87SwchFDdea+vTLNkBNyRGVxk0BqUIFj87vcvvM29CE7GhGMuhOtGJP6P1biOsQKBgG3bXojTbRvDPdjctKd4947Xh+0BWzIMYuCjPbrOltGZZIy5vVDytFg+XW4CyaUm5981vy7WytqU2Afy8kFBCgi8HVr3FRxeXlhh/bWnA7i8o6K+LOC2Is0zmh35cidIKobKf0p75BrLLzL/7F7PaqeX7Wcm2GSGO4odgI0Nqh15
06b60b50-db66-4431-a7fa-b5693e7bfb3c	7a6f4526-fbfe-41fd-945b-cc133a2ff78e	keyUse	ENC
ea490ff1-409d-45c3-965e-5b7f7edc0d1d	ea2487af-e4ce-4b54-a756-adc54d6ee109	kid	234538a1-7369-4836-a943-7213fbfca84b
81febb65-76c2-4b8d-bdbb-534c0c431dc0	ea2487af-e4ce-4b54-a756-adc54d6ee109	algorithm	HS512
63c8cf3a-571e-4e0b-a0e3-ec94aca855a5	ea2487af-e4ce-4b54-a756-adc54d6ee109	secret	DYXNKB2-d_-WDuiqEIb3YfeeRv9hsX73lUgcX0guaM5w98NvdJ-4lK5fSc__LnuUgfegHJj_FXv10Dlq0qbsI1QKr3oc-UxwAX1sS0_qeiWDnYE_zZQb_PPXo43ekzZegt3CJ15QGc8mOz6n7EJDmbSRsHjczCOhdL7kDx2pqb4
4ae79f8c-8800-4a98-8699-ab63cf4ebd28	ea2487af-e4ce-4b54-a756-adc54d6ee109	priority	100
4a8484c5-5282-4adb-a9dd-19c0853e390e	4c0d100a-0d97-4370-9279-4b0d068cd7f3	secret	xNg9GcAjXQTJ8q1-98-bpA
79053302-fe0e-4e1d-95ec-926ee657f29c	4c0d100a-0d97-4370-9279-4b0d068cd7f3	priority	100
6446f7b1-b01a-4f15-8021-c695e0c89a40	4c0d100a-0d97-4370-9279-4b0d068cd7f3	kid	feae4125-982a-4374-acbe-933833bb9d27
767e82c5-374e-43f2-a842-9b195d60ec6f	8ce50354-33c1-4973-b7e0-b35a1c382d53	kc.user.profile.config	{"attributes":[{"name":"username","displayName":"${username}","validations":{"length":{"min":3,"max":255},"username-prohibited-characters":{},"up-username-not-idn-homograph":{}},"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false},{"name":"email","displayName":"${email}","validations":{"email":{},"length":{"max":255}},"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false},{"name":"firstName","displayName":"${firstName}","validations":{"length":{"max":255},"person-name-prohibited-characters":{}},"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false},{"name":"lastName","displayName":"${lastName}","validations":{"length":{"max":255},"person-name-prohibited-characters":{}},"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false}],"groups":[{"name":"user-metadata","displayHeader":"User metadata","displayDescription":"Attributes, which refer to user metadata"}]}
4ce6c057-5c47-4e47-88ba-842264a150f4	dd389030-7560-4a8e-ae2a-3a648b3b2f46	max-clients	200
354dcce8-0740-4e2f-8be5-9f951ee2a4a9	f1f3c57b-a463-48c2-96a0-5feb97f4c489	allow-default-scopes	true
6bd35535-8db8-4ecf-9f06-af564dc5981b	aa4345a8-2f1a-46a0-9fcb-1936f1778f15	host-sending-registration-request-must-match	true
0a50f9e6-0371-4d49-befb-ae8e6270b7a6	aa4345a8-2f1a-46a0-9fcb-1936f1778f15	client-uris-must-match	true
6f5010af-504f-417e-ae3e-448d075f1f23	f1343178-4c7f-4e17-afad-25993d032ebf	privateKey	MIIEowIBAAKCAQEA4hNSkNRoZ2o6d3fMe3UEnDWVG0bRBfeE1K1fvYjN5oiwAdC/mn9J/uMNZF+e40Dwrg+JsjarJtSxdrG3+KNwd3E2oQbrGh041H/BE0BcEqIm6IqfSj6Ia1qz27u91FjUFtWdX/g0+cJmVKnkOOO8mwyfX6DMWj62peSbWjz8MCIBY5ALxtuUqWd4oL+XtNuyKe5/Z/EERyBHxLMBY6/0P3ngN0wYdYcgh7M7W/t62dioXAOBzJ3SdqD1GqtO+LMYOghB7AZdngR2fyLNIZx9qQNChsevMC+p3q2KCJ3xNcNiVRkWlPPa7WP7ZyMIAIUeS3mSGUweRQgI94riHBVo/wIDAQABAoIBAEt/ZG1VYeBXS1smOLVp6LY59qd7SMaTWFql43kqPIimURDqI3J228ExFgHVJPyDbVzTd4p6U0HOec1HoEZ6Xk6lEjdIVi8MXzQnzdSeA6F9YTz7PiLPK0OesL3KvqQxXfKaN8oa26Yk04OmkL6m3w9wcbC/xD7G/rv70h2ajCWONOUTArh3LwhaoTsaAkpZ9qq8YzEl805fNyRnXJkBA7YXl4tKpEA9ppPU/7e7/zu4ozh5+Q0xJaqQ8hsherHVd22RAJfibDDkfZh7vQbyYirUk4CI6HRlKTer9AGjf6WQ6mgox0XUhEAy3e1pBi0/+qqSNqTyx9dbpTGv/g/tzCECgYEA96RrUJ+XsU0StsDxjoS7Xk9k/G3kw7k8Skmku+3DfpHuAquDD6VZ+776IGLscUdwBUV7imEntx/plkBVjmOHWkOOyOwp2vppp09TAHvDDPYg2HcYZjpujZdzX8pJasV85pUsJKh8d3xN2ELH4Hd5Uy4up7y436Bg5YVZ/rO9AykCgYEA6bSSDauDJreeRBaOOWwPAQ3l3y2ATeKSEfpuDs7fO9XKxqgLAr5r5mv+kTiBqAu7NOmxwOvwSIoJE+XThSuLmH87AknGPQbVecOZXg5/VkvTTESM3GWU+HnKjmXTMDgriKyKoHtz4N8qUySmKQeDDoeDp6zetFAo8e3KbP0D9+cCgYAcvonyTsP1wYN1kQm4yDFTbhXDsyHFkh+sY8XqRlvVuiyNRMkurLu4G9++mJznPSqEgh8n3cUVXW/oj8kegPD6CjNtoPPuxfgzgmKZAMSQIZWIarJ7Uzb32md66+j/qrKntRLtolzoJZaHjqDSrit3+zlRIPe4hU4Z9hOPG9/JmQKBgC6QnfE/VThnqY8jd18Vmr+5By46oK/kDvqqDTfCHFSNuoNuhBMd4d3dcrF4sszK2ZgnYBVybUPmzPw79LM6A+x0nUtNa8RJEkvanzpQZSrKnOU7W12ml9ISYjuRKk0XRAVNa6miL2qEzKgYS0sthf1lHuRP22fN+PqLSKQCncHNAoGBAMVFFDxXHKQc9NHZXbb9sZ0eRB+RGesPZ+G8fSi1DLUSMfLbeYxJxDdSVo+RriHhc73b1A8Jcwc57xMlM+77TXJV1vt2cS9dqT9NURWimCpIjtCGD0LikBRh7DniJe2/e8dZTKKOO4Xjz36KcwH2P8NawTiomFbJoO6/U9iJiaJA
673b2fde-b3d3-4c8a-8d50-87b1f2dff5ff	f1343178-4c7f-4e17-afad-25993d032ebf	certificate	MIICtzCCAZ8CBgGi1cP3lDANBgkqhkiG9w0BAQsFADAfMR0wGwYDVQQDDBRSYWRpdXMtUmVhbG0tZXhhbXBsZTAeFw0yNzAxMDIwOTM2NTlaFw0zNzAxMDIwOTM4MzlaMB8xHTAbBgNVBAMMFFJhZGl1cy1SZWFsbS1leGFtcGxlMIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA4hNSkNRoZ2o6d3fMe3UEnDWVG0bRBfeE1K1fvYjN5oiwAdC/mn9J/uMNZF+e40Dwrg+JsjarJtSxdrG3+KNwd3E2oQbrGh041H/BE0BcEqIm6IqfSj6Ia1qz27u91FjUFtWdX/g0+cJmVKnkOOO8mwyfX6DMWj62peSbWjz8MCIBY5ALxtuUqWd4oL+XtNuyKe5/Z/EERyBHxLMBY6/0P3ngN0wYdYcgh7M7W/t62dioXAOBzJ3SdqD1GqtO+LMYOghB7AZdngR2fyLNIZx9qQNChsevMC+p3q2KCJ3xNcNiVRkWlPPa7WP7ZyMIAIUeS3mSGUweRQgI94riHBVo/wIDAQABMA0GCSqGSIb3DQEBCwUAA4IBAQAIwxJregISS6YvREMmRI+9IHYmaPXpgQxeF8dg0WCLZVz+rB2gL/iDWrZKUTXWXSeZ4I/rp3tTQxLsFyWBGwVkqP5kjHqCHnTwGwmHwDPjuHh9Rss+CxLgHjrZ3E3xgJno+t8oJRtD67YuLq1QQYExfn2rA2zu2kY2QfyhRGoonv+7JPO2KAWDaeaivNSmksY/P7EKc5euJtol9qsv7t6Vryd+NMwE7FVZbxfmE1/ykvfuwiypiFaBXxguxLp4Hq1QvAIRle4nIGIcgL/A87Y11YKW55gWPI8YSttISNoI0IJKKe0pWYs9e9IYHG02E5XiNvDW9/Fz9AzI6Tkub+sm
405ffaa2-64ce-41e2-a4a8-bf6c59c9cf56	f1343178-4c7f-4e17-afad-25993d032ebf	priority	100
7688f2a9-b479-42b6-9199-c927bb9283ee	b8b77685-777a-47d1-ae84-195f1fc3a547	algorithm	HS256
b9218cbc-799c-44b0-a58e-8fcbfb5e5cb3	b8b77685-777a-47d1-ae84-195f1fc3a547	secret	waHFd_az_eHPgqeMsSeOoTSA9HsPpXa1PHg7hHsaH8-1MvevRzYOH_5D7l6s81JDeV-egsE8RcQlhvTXP4MB3el4UtNgk2RMvMDgzlXNM0n8CkJXsg6WHOZKh6klXlyJogGE9RqAe9WnIW9EtqxueSC3cA-zmZB5K3Z1ljku2rk
089ab0ae-32ee-46d3-a6bd-450c77ee4016	b8b77685-777a-47d1-ae84-195f1fc3a547	kid	fae2b878-37ab-4052-8523-1893b9c6eed1
91156e9a-262a-4a48-9ba7-db14446332c7	b8b77685-777a-47d1-ae84-195f1fc3a547	priority	100
08ce27c3-b2b0-4040-bba5-a35e83df4331	b846abaa-d67a-4e35-bf66-66eade0d7521	allowed-protocol-mapper-types	oidc-usermodel-property-mapper
ac74d436-e31b-4eed-ac6f-77527ac45072	b846abaa-d67a-4e35-bf66-66eade0d7521	allowed-protocol-mapper-types	saml-user-property-mapper
e23b3a7b-cef8-4c55-ba97-5ce06cba9070	b846abaa-d67a-4e35-bf66-66eade0d7521	allowed-protocol-mapper-types	saml-user-attribute-mapper
09ad4a34-9768-485b-8333-448ba7a36b5a	b846abaa-d67a-4e35-bf66-66eade0d7521	allowed-protocol-mapper-types	oidc-sha256-pairwise-sub-mapper
41ea3509-e0ac-4b5a-b0e4-79b0754e993d	b846abaa-d67a-4e35-bf66-66eade0d7521	allowed-protocol-mapper-types	oidc-address-mapper
c0beb921-e1af-41ee-bf05-9fffb1a9264b	b846abaa-d67a-4e35-bf66-66eade0d7521	allowed-protocol-mapper-types	oidc-full-name-mapper
4c34da24-60e4-4d60-8d30-38ff0ca7040f	b846abaa-d67a-4e35-bf66-66eade0d7521	allowed-protocol-mapper-types	saml-role-list-mapper
bfdaab47-c7f5-4384-acfe-393462d18c73	056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	allowed-protocol-mapper-types	saml-user-property-mapper
2d9dfd46-bc9d-4528-88ed-967e496042ed	056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	allowed-protocol-mapper-types	oidc-sha256-pairwise-sub-mapper
450cd2a2-bab5-4f1f-aff6-5bdadec82352	056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	allowed-protocol-mapper-types	saml-role-list-mapper
dc92f0b6-265e-4a95-a102-113de45bfa99	056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	allowed-protocol-mapper-types	oidc-address-mapper
78ef0c1d-6239-4203-8280-13c25e862388	056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	allowed-protocol-mapper-types	saml-user-attribute-mapper
72bf81b3-9737-4e31-9637-057c7ed2c6ee	056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	allowed-protocol-mapper-types	oidc-usermodel-attribute-mapper
b64ec653-72ff-482b-8b05-9a14f504a080	056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	allowed-protocol-mapper-types	oidc-usermodel-property-mapper
00d3b928-9bb0-4536-99ca-6cebf8da4199	056cc8a1-092f-4db3-b38e-8b5e1adaa9ad	allowed-protocol-mapper-types	oidc-full-name-mapper
e19ffda0-0bc4-4bde-b487-9740142afd3b	cdda70c7-f73c-4f73-8332-fabab8595129	algorithm	HS512
e4642717-12cb-4518-ae01-6a7e0e2c1b75	cdda70c7-f73c-4f73-8332-fabab8595129	secret	fJGqjJ7A6TcbJ9Vje06kzA_KVLrbWOyw8lLGdtCP8uuR0CUU75Tdg7qYwE-UT5K4RKoUYFng-PwzRGHbmfASodVwaItDXnp6ymoM6YcP05uvV8xJuMbyjBHGq__dw9WRH4HiA1rmPq-QdPRDx0Ml-2LpLVLmppqKLCUHSzAsjFM
84370d05-3730-41b3-8917-164e9cde8055	cdda70c7-f73c-4f73-8332-fabab8595129	priority	100
835cfd97-9a1b-42cb-aa20-484212eb962f	cdda70c7-f73c-4f73-8332-fabab8595129	kid	3ceef2c4-855c-4746-be0f-5527add1476a
0dd01e01-1028-4394-a4d1-81a505ccf924	221fc064-c69f-4f0d-a599-edb302e70457	kc.user.profile.config	{"attributes":[{"name":"username","displayName":"${username}","validations":{"length":{"min":3,"max":255},"username-prohibited-characters":{},"up-username-not-idn-homograph":{}},"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false},{"name":"email","displayName":"${email}","validations":{"email":{},"length":{"max":255}},"required":{"roles":["user"]},"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false},{"name":"firstName","displayName":"${firstName}","validations":{"length":{"max":255},"person-name-prohibited-characters":{}},"required":{"roles":["user"]},"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false},{"name":"lastName","displayName":"${lastName}","validations":{"length":{"max":255},"person-name-prohibited-characters":{}},"required":{"roles":["user"]},"permissions":{"view":["admin","user"],"edit":["admin","user"]},"multivalued":false}],"groups":[{"name":"user-metadata","displayHeader":"User metadata","displayDescription":"Attributes, which refer to user metadata"}],"unmanagedAttributePolicy":"ENABLED"}
\.


--
-- Data for Name: composite_role; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.composite_role (composite, child_role) FROM stdin;
5b79b1bb-3f4b-491f-93e9-292199f1cc56	75c4eef9-afba-4621-a53b-78ad7c822b9b
5b79b1bb-3f4b-491f-93e9-292199f1cc56	c7dc8e47-415d-40ae-b5ad-b309692135aa
5b79b1bb-3f4b-491f-93e9-292199f1cc56	95e11544-aec7-4f01-84ae-f31647c0ba4f
5b79b1bb-3f4b-491f-93e9-292199f1cc56	5124b90a-644c-4e66-ad93-9443ed57ca82
5b79b1bb-3f4b-491f-93e9-292199f1cc56	840f25d3-96ba-4baf-9964-cfe6c4c33bd9
5b79b1bb-3f4b-491f-93e9-292199f1cc56	8f9a338b-7a2f-474b-bc64-4cc5c4a04228
5b79b1bb-3f4b-491f-93e9-292199f1cc56	59833da9-9298-474f-a7dc-5c431d24bde1
5b79b1bb-3f4b-491f-93e9-292199f1cc56	1a0a6afa-cf38-4805-8dfd-c756f5888e0d
5b79b1bb-3f4b-491f-93e9-292199f1cc56	c5a50d51-f3d9-430d-abda-766cefaa5048
5b79b1bb-3f4b-491f-93e9-292199f1cc56	0177f3a6-e6eb-49f5-9e13-69307b760141
5b79b1bb-3f4b-491f-93e9-292199f1cc56	ca34bf38-2828-4769-89eb-8aac384354e5
5b79b1bb-3f4b-491f-93e9-292199f1cc56	319dd2ef-49d4-4737-bb64-a2ab76efcf21
5b79b1bb-3f4b-491f-93e9-292199f1cc56	f8d760ad-6625-4a11-84c4-b5ae340ae892
5b79b1bb-3f4b-491f-93e9-292199f1cc56	284ff9bb-53bd-42bc-aaac-97c4943b1250
5b79b1bb-3f4b-491f-93e9-292199f1cc56	387fa231-5936-4e4a-9ba0-512c40d8068f
5b79b1bb-3f4b-491f-93e9-292199f1cc56	ade3de28-d34c-4bb8-b1ba-f35709a0b2b7
5b79b1bb-3f4b-491f-93e9-292199f1cc56	48a00ea7-3a2e-4ea5-bf80-77b1316259e3
5b79b1bb-3f4b-491f-93e9-292199f1cc56	2d2248ae-a2c1-4933-a560-3e0de4c29093
5124b90a-644c-4e66-ad93-9443ed57ca82	2d2248ae-a2c1-4933-a560-3e0de4c29093
5124b90a-644c-4e66-ad93-9443ed57ca82	387fa231-5936-4e4a-9ba0-512c40d8068f
840f25d3-96ba-4baf-9964-cfe6c4c33bd9	ade3de28-d34c-4bb8-b1ba-f35709a0b2b7
87927e82-67dd-487a-bff8-f0bdc6354128	c2aebb4e-fc3a-4328-b892-39de376d6eda
87927e82-67dd-487a-bff8-f0bdc6354128	b17caa4e-7aaa-4e3a-a202-54ece4514bb8
b17caa4e-7aaa-4e3a-a202-54ece4514bb8	4613cc8e-15f9-48c9-ad0f-0633f23e4d1a
14ac02c5-4b06-49ca-ad6e-cb7c342275a8	acb3060d-133e-4bf5-98d9-9a385c253962
5b79b1bb-3f4b-491f-93e9-292199f1cc56	efcf94ae-4fca-42c9-9182-8310d3a309e7
87927e82-67dd-487a-bff8-f0bdc6354128	3088c0b5-3333-4644-ab53-8a9dc2f14bca
87927e82-67dd-487a-bff8-f0bdc6354128	a5a8b263-acb1-416c-ac9a-6a4d415ea0c0
5b79b1bb-3f4b-491f-93e9-292199f1cc56	9852f179-a7cf-4e78-b02d-ab2b2c69888f
5b79b1bb-3f4b-491f-93e9-292199f1cc56	9a9ac3c1-1d03-442b-8742-bd551cb1924c
5b79b1bb-3f4b-491f-93e9-292199f1cc56	b605146c-7472-4c81-ba67-cdb481347c7d
5b79b1bb-3f4b-491f-93e9-292199f1cc56	e2d30a47-e26b-4714-a8af-f01a013a0303
5b79b1bb-3f4b-491f-93e9-292199f1cc56	2817ef7b-b07a-4648-9826-60fa50929553
5b79b1bb-3f4b-491f-93e9-292199f1cc56	41cbe824-f147-468a-a962-e516369f4270
5b79b1bb-3f4b-491f-93e9-292199f1cc56	df5c9b9c-d7ac-47a2-944f-7829b9b60f49
5b79b1bb-3f4b-491f-93e9-292199f1cc56	943c4246-c440-4867-9d4a-a43ccf1812b3
5b79b1bb-3f4b-491f-93e9-292199f1cc56	ed0af291-fa99-4c83-baac-986d699055d6
5b79b1bb-3f4b-491f-93e9-292199f1cc56	018e714b-1390-4d4b-972d-7ce8d17e413d
5b79b1bb-3f4b-491f-93e9-292199f1cc56	07a128ea-9157-4bb3-84aa-2d9ce2374906
5b79b1bb-3f4b-491f-93e9-292199f1cc56	2bc5e644-6255-488c-b39c-e04ce96ae372
5b79b1bb-3f4b-491f-93e9-292199f1cc56	bc6a4692-a140-415a-858c-cbc3f3f17780
5b79b1bb-3f4b-491f-93e9-292199f1cc56	ce0d6f86-0423-4d6c-98c4-ccb010a77f58
5b79b1bb-3f4b-491f-93e9-292199f1cc56	8c2ed904-e046-4563-a055-0903ce23dd8b
5b79b1bb-3f4b-491f-93e9-292199f1cc56	5962f2bd-8fe0-4cde-ac55-89dc83366250
5b79b1bb-3f4b-491f-93e9-292199f1cc56	c26f24ba-491b-421c-afcf-05572fe18c40
b605146c-7472-4c81-ba67-cdb481347c7d	c26f24ba-491b-421c-afcf-05572fe18c40
b605146c-7472-4c81-ba67-cdb481347c7d	ce0d6f86-0423-4d6c-98c4-ccb010a77f58
e2d30a47-e26b-4714-a8af-f01a013a0303	8c2ed904-e046-4563-a055-0903ce23dd8b
121d0294-a0fa-454b-a11b-88de19bc6d48	a7f44d78-f3f4-446b-acc3-fdf0fabd5d19
121d0294-a0fa-454b-a11b-88de19bc6d48	6f8976a0-3d4f-4ac6-9731-cab11f96b5e8
121d0294-a0fa-454b-a11b-88de19bc6d48	c8656812-c12a-46ca-ab53-781a8b114b94
121d0294-a0fa-454b-a11b-88de19bc6d48	6e6c2163-e5ca-4047-84eb-849f2c37d1e9
610a2478-2bf5-4360-8687-0c18e6ba0c6d	3ed867b7-6c02-478b-b95c-24535f55ae53
610a2478-2bf5-4360-8687-0c18e6ba0c6d	94cc2f4e-fccd-49be-a908-8584f90050db
610a2478-2bf5-4360-8687-0c18e6ba0c6d	7766c687-4d29-46c1-a83f-1986cfeaa5d7
610a2478-2bf5-4360-8687-0c18e6ba0c6d	baa827b7-3176-4a93-881f-5a15716ed3f0
610a2478-2bf5-4360-8687-0c18e6ba0c6d	6b1b5538-9698-4081-ad7c-05435ec94640
610a2478-2bf5-4360-8687-0c18e6ba0c6d	401c9e7a-dc4e-4ebb-acf6-9621b2b578b5
610a2478-2bf5-4360-8687-0c18e6ba0c6d	1b13c918-307b-4206-9cc7-126666189c52
610a2478-2bf5-4360-8687-0c18e6ba0c6d	77ca153c-bd65-4817-b7ee-5cd27750cd4d
610a2478-2bf5-4360-8687-0c18e6ba0c6d	69a4a269-f777-4852-b8ae-fea057ebebd7
610a2478-2bf5-4360-8687-0c18e6ba0c6d	40de4ddc-db02-4c08-97d4-2ee3eea2ee62
610a2478-2bf5-4360-8687-0c18e6ba0c6d	8d521826-83db-4b18-b0e2-3a862fc55f03
610a2478-2bf5-4360-8687-0c18e6ba0c6d	3376c66b-a1a1-4e6a-a90a-1ff58779fc3c
610a2478-2bf5-4360-8687-0c18e6ba0c6d	e627e97b-143c-4070-a836-73bf42c016e9
610a2478-2bf5-4360-8687-0c18e6ba0c6d	d9490582-219e-4591-9a46-365750312061
610a2478-2bf5-4360-8687-0c18e6ba0c6d	3d154557-facb-4649-9667-46217c2ae15c
610a2478-2bf5-4360-8687-0c18e6ba0c6d	72b31450-6b88-4bb3-8648-ae90268bff6c
610a2478-2bf5-4360-8687-0c18e6ba0c6d	c7e5b6d1-868f-4835-bfac-163caacfec2e
610a2478-2bf5-4360-8687-0c18e6ba0c6d	d939e4fe-eb89-4397-a52f-a57325a18f38
6b1b5538-9698-4081-ad7c-05435ec94640	1b13c918-307b-4206-9cc7-126666189c52
6b1b5538-9698-4081-ad7c-05435ec94640	7766c687-4d29-46c1-a83f-1986cfeaa5d7
a3314d63-2c7b-4272-b0cc-4df728e8e480	7f2aa8a7-3874-4d23-b9e9-36995b059efb
c8656812-c12a-46ca-ab53-781a8b114b94	1e29b8b7-b11d-4db8-935b-dcf56cee909c
d939e4fe-eb89-4397-a52f-a57325a18f38	94cc2f4e-fccd-49be-a908-8584f90050db
5b79b1bb-3f4b-491f-93e9-292199f1cc56	f31c05bf-9901-41d0-a57f-3851d6f2096e
\.


--
-- Data for Name: credential; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.credential (id, salt, type, user_id, created_date, user_label, secret_data, credential_data, priority, version) FROM stdin;
98a0cc0d-d210-44e4-a8c7-4b9dae78bbdb	\N	password	fbe40752-54fe-4965-8c78-e5112ab52108	1798882719970	\N	{"value":"AvWLr3Nb+hFwfSlccXDDrsgx1jkc3N4wJJkXaopUy24=","salt":"hAKizQwKdFdmqNaKtV33VA==","additionalParameters":{}}	{"hashIterations":5,"algorithm":"argon2","additionalParameters":{"hashLength":["32"],"memory":["7168"],"type":["id"],"version":["1.3"],"parallelism":["1"]}}	10	0
bc50b0cf-0585-4650-88c4-9285ccea53f4	\N	password	bd56fd1c-52f0-43fa-99d9-7ebfd7192854	1798882721037	\N	{"value":"sfAc6Dp9KscmvgzdbUV2ZTivN8neXNDwjx2mj7VlX+Q=","salt":"LT5H7GIKD1J+GgxaqwI/Gw==","additionalParameters":{}}	{"hashIterations":5,"algorithm":"argon2","additionalParameters":{"hashLength":["32"],"memory":["7168"],"type":["id"],"version":["1.3"],"parallelism":["1"]}}	10	0
63700b70-94dc-4678-aec4-36a87c86fdfa	\N	password	b9f4aedd-cfd0-4afb-a38d-5940782f4e91	1798882721109	\N	{"value":"evl5CcfzEoovATzOqoqy3wIzRkDY0r36u/IaEPUChjQ=","salt":"kvL0l1QFIqu6iLxwfD4ARg==","additionalParameters":{}}	{"hashIterations":5,"algorithm":"argon2","additionalParameters":{"hashLength":["32"],"memory":["7168"],"type":["id"],"version":["1.3"],"parallelism":["1"]}}	10	0
ec1100b2-ea8c-406e-9d9f-62656892242e	\N	password	a76139fd-4676-464b-97a8-dbe9dfee358d	1798882721170	\N	{"value":"rDiY18RLVVKTt3eVkZ/Z0Y0yDn0qgsnGbYQMDiR7E9I=","salt":"VcgQrDRRVJYLWiOFbQ3epw==","additionalParameters":{}}	{"hashIterations":5,"algorithm":"argon2","additionalParameters":{"hashLength":["32"],"memory":["7168"],"type":["id"],"version":["1.3"],"parallelism":["1"]}}	10	0
bd56fd1c-52f0-43fa-99d9-7ebfd7192854	\N	radius-password	bd56fd1c-52f0-43fa-99d9-7ebfd7192854	\N	\N	{"password":"testUser-Radius-Password-1"}	{}	20	0
\.


--
-- Data for Name: databasechangelog; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.databasechangelog (id, author, filename, dateexecuted, orderexecuted, exectype, md5sum, description, comments, tag, liquibase, contexts, labels, deployment_id) FROM stdin;
1.0.0.Final-KEYCLOAK-5461	sthorger@redhat.com	META-INF/jpa-changelog-1.0.0.Final.xml	2027-01-02 09:38:36.983804	1	EXECUTED	9:6f1016664e21e16d26517a4418f5e3df	createTable tableName=APPLICATION_DEFAULT_ROLES; createTable tableName=CLIENT; createTable tableName=CLIENT_SESSION; createTable tableName=CLIENT_SESSION_ROLE; createTable tableName=COMPOSITE_ROLE; createTable tableName=CREDENTIAL; createTable tab...		\N	4.25.1	\N	\N	8882716848
1.0.0.Final-KEYCLOAK-5461	sthorger@redhat.com	META-INF/db2-jpa-changelog-1.0.0.Final.xml	2027-01-02 09:38:36.992828	2	MARK_RAN	9:828775b1596a07d1200ba1d49e5e3941	createTable tableName=APPLICATION_DEFAULT_ROLES; createTable tableName=CLIENT; createTable tableName=CLIENT_SESSION; createTable tableName=CLIENT_SESSION_ROLE; createTable tableName=COMPOSITE_ROLE; createTable tableName=CREDENTIAL; createTable tab...		\N	4.25.1	\N	\N	8882716848
1.1.0.Beta1	sthorger@redhat.com	META-INF/jpa-changelog-1.1.0.Beta1.xml	2027-01-02 09:38:37.010559	3	EXECUTED	9:5f090e44a7d595883c1fb61f4b41fd38	delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION; createTable tableName=CLIENT_ATTRIBUTES; createTable tableName=CLIENT_SESSION_NOTE; createTable tableName=APP_NODE_REGISTRATIONS; addColumn table...		\N	4.25.1	\N	\N	8882716848
1.1.0.Final	sthorger@redhat.com	META-INF/jpa-changelog-1.1.0.Final.xml	2027-01-02 09:38:37.014328	4	EXECUTED	9:c07e577387a3d2c04d1adc9aaad8730e	renameColumn newColumnName=EVENT_TIME, oldColumnName=TIME, tableName=EVENT_ENTITY		\N	4.25.1	\N	\N	8882716848
1.2.0.Beta1	psilva@redhat.com	META-INF/jpa-changelog-1.2.0.Beta1.xml	2027-01-02 09:38:37.047303	5	EXECUTED	9:b68ce996c655922dbcd2fe6b6ae72686	delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION_NOTE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION; createTable tableName=PROTOCOL_MAPPER; createTable tableName=PROTOCOL_MAPPER_CONFIG; createTable tableName=...		\N	4.25.1	\N	\N	8882716848
1.2.0.Beta1	psilva@redhat.com	META-INF/db2-jpa-changelog-1.2.0.Beta1.xml	2027-01-02 09:38:37.050635	6	MARK_RAN	9:543b5c9989f024fe35c6f6c5a97de88e	delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION_NOTE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION; createTable tableName=PROTOCOL_MAPPER; createTable tableName=PROTOCOL_MAPPER_CONFIG; createTable tableName=...		\N	4.25.1	\N	\N	8882716848
1.2.0.RC1	bburke@redhat.com	META-INF/jpa-changelog-1.2.0.CR1.xml	2027-01-02 09:38:37.081291	7	EXECUTED	9:765afebbe21cf5bbca048e632df38336	delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION_NOTE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION_NOTE; delete tableName=USER_SESSION; createTable tableName=MIGRATION_MODEL; createTable tableName=IDENTITY_P...		\N	4.25.1	\N	\N	8882716848
1.2.0.RC1	bburke@redhat.com	META-INF/db2-jpa-changelog-1.2.0.CR1.xml	2027-01-02 09:38:37.084409	8	MARK_RAN	9:db4a145ba11a6fdaefb397f6dbf829a1	delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION_NOTE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION_NOTE; delete tableName=USER_SESSION; createTable tableName=MIGRATION_MODEL; createTable tableName=IDENTITY_P...		\N	4.25.1	\N	\N	8882716848
1.2.0.Final	keycloak	META-INF/jpa-changelog-1.2.0.Final.xml	2027-01-02 09:38:37.087564	9	EXECUTED	9:9d05c7be10cdb873f8bcb41bc3a8ab23	update tableName=CLIENT; update tableName=CLIENT; update tableName=CLIENT		\N	4.25.1	\N	\N	8882716848
1.3.0	bburke@redhat.com	META-INF/jpa-changelog-1.3.0.xml	2027-01-02 09:38:37.114996	10	EXECUTED	9:18593702353128d53111f9b1ff0b82b8	delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION_PROT_MAPPER; delete tableName=CLIENT_SESSION_NOTE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION_NOTE; delete tableName=USER_SESSION; createTable tableName=ADMI...		\N	4.25.1	\N	\N	8882716848
1.4.0	bburke@redhat.com	META-INF/jpa-changelog-1.4.0.xml	2027-01-02 09:38:37.133712	11	EXECUTED	9:6122efe5f090e41a85c0f1c9e52cbb62	delete tableName=CLIENT_SESSION_AUTH_STATUS; delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION_PROT_MAPPER; delete tableName=CLIENT_SESSION_NOTE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION_NOTE; delete table...		\N	4.25.1	\N	\N	8882716848
1.4.0	bburke@redhat.com	META-INF/db2-jpa-changelog-1.4.0.xml	2027-01-02 09:38:37.137487	12	MARK_RAN	9:e1ff28bf7568451453f844c5d54bb0b5	delete tableName=CLIENT_SESSION_AUTH_STATUS; delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION_PROT_MAPPER; delete tableName=CLIENT_SESSION_NOTE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION_NOTE; delete table...		\N	4.25.1	\N	\N	8882716848
1.5.0	bburke@redhat.com	META-INF/jpa-changelog-1.5.0.xml	2027-01-02 09:38:37.147952	13	EXECUTED	9:7af32cd8957fbc069f796b61217483fd	delete tableName=CLIENT_SESSION_AUTH_STATUS; delete tableName=CLIENT_SESSION_ROLE; delete tableName=CLIENT_SESSION_PROT_MAPPER; delete tableName=CLIENT_SESSION_NOTE; delete tableName=CLIENT_SESSION; delete tableName=USER_SESSION_NOTE; delete table...		\N	4.25.1	\N	\N	8882716848
1.6.1_from15	mposolda@redhat.com	META-INF/jpa-changelog-1.6.1.xml	2027-01-02 09:38:37.155522	14	EXECUTED	9:6005e15e84714cd83226bf7879f54190	addColumn tableName=REALM; addColumn tableName=KEYCLOAK_ROLE; addColumn tableName=CLIENT; createTable tableName=OFFLINE_USER_SESSION; createTable tableName=OFFLINE_CLIENT_SESSION; addPrimaryKey constraintName=CONSTRAINT_OFFL_US_SES_PK2, tableName=...		\N	4.25.1	\N	\N	8882716848
1.6.1_from16-pre	mposolda@redhat.com	META-INF/jpa-changelog-1.6.1.xml	2027-01-02 09:38:37.156947	15	MARK_RAN	9:bf656f5a2b055d07f314431cae76f06c	delete tableName=OFFLINE_CLIENT_SESSION; delete tableName=OFFLINE_USER_SESSION		\N	4.25.1	\N	\N	8882716848
1.6.1_from16	mposolda@redhat.com	META-INF/jpa-changelog-1.6.1.xml	2027-01-02 09:38:37.158931	16	MARK_RAN	9:f8dadc9284440469dcf71e25ca6ab99b	dropPrimaryKey constraintName=CONSTRAINT_OFFLINE_US_SES_PK, tableName=OFFLINE_USER_SESSION; dropPrimaryKey constraintName=CONSTRAINT_OFFLINE_CL_SES_PK, tableName=OFFLINE_CLIENT_SESSION; addColumn tableName=OFFLINE_USER_SESSION; update tableName=OF...		\N	4.25.1	\N	\N	8882716848
1.6.1	mposolda@redhat.com	META-INF/jpa-changelog-1.6.1.xml	2027-01-02 09:38:37.160818	17	EXECUTED	9:d41d8cd98f00b204e9800998ecf8427e	empty		\N	4.25.1	\N	\N	8882716848
1.7.0	bburke@redhat.com	META-INF/jpa-changelog-1.7.0.xml	2027-01-02 09:38:37.178056	18	EXECUTED	9:3368ff0be4c2855ee2dd9ca813b38d8e	createTable tableName=KEYCLOAK_GROUP; createTable tableName=GROUP_ROLE_MAPPING; createTable tableName=GROUP_ATTRIBUTE; createTable tableName=USER_GROUP_MEMBERSHIP; createTable tableName=REALM_DEFAULT_GROUPS; addColumn tableName=IDENTITY_PROVIDER; ...		\N	4.25.1	\N	\N	8882716848
1.8.0	mposolda@redhat.com	META-INF/jpa-changelog-1.8.0.xml	2027-01-02 09:38:37.192372	19	EXECUTED	9:8ac2fb5dd030b24c0570a763ed75ed20	addColumn tableName=IDENTITY_PROVIDER; createTable tableName=CLIENT_TEMPLATE; createTable tableName=CLIENT_TEMPLATE_ATTRIBUTES; createTable tableName=TEMPLATE_SCOPE_MAPPING; dropNotNullConstraint columnName=CLIENT_ID, tableName=PROTOCOL_MAPPER; ad...		\N	4.25.1	\N	\N	8882716848
1.8.0-2	keycloak	META-INF/jpa-changelog-1.8.0.xml	2027-01-02 09:38:37.196585	20	EXECUTED	9:f91ddca9b19743db60e3057679810e6c	dropDefaultValue columnName=ALGORITHM, tableName=CREDENTIAL; update tableName=CREDENTIAL		\N	4.25.1	\N	\N	8882716848
1.8.0	mposolda@redhat.com	META-INF/db2-jpa-changelog-1.8.0.xml	2027-01-02 09:38:37.198787	21	MARK_RAN	9:831e82914316dc8a57dc09d755f23c51	addColumn tableName=IDENTITY_PROVIDER; createTable tableName=CLIENT_TEMPLATE; createTable tableName=CLIENT_TEMPLATE_ATTRIBUTES; createTable tableName=TEMPLATE_SCOPE_MAPPING; dropNotNullConstraint columnName=CLIENT_ID, tableName=PROTOCOL_MAPPER; ad...		\N	4.25.1	\N	\N	8882716848
1.8.0-2	keycloak	META-INF/db2-jpa-changelog-1.8.0.xml	2027-01-02 09:38:37.200603	22	MARK_RAN	9:f91ddca9b19743db60e3057679810e6c	dropDefaultValue columnName=ALGORITHM, tableName=CREDENTIAL; update tableName=CREDENTIAL		\N	4.25.1	\N	\N	8882716848
1.9.0	mposolda@redhat.com	META-INF/jpa-changelog-1.9.0.xml	2027-01-02 09:38:37.211603	23	EXECUTED	9:bc3d0f9e823a69dc21e23e94c7a94bb1	update tableName=REALM; update tableName=REALM; update tableName=REALM; update tableName=REALM; update tableName=CREDENTIAL; update tableName=CREDENTIAL; update tableName=CREDENTIAL; update tableName=REALM; update tableName=REALM; customChange; dr...		\N	4.25.1	\N	\N	8882716848
1.9.1	keycloak	META-INF/jpa-changelog-1.9.1.xml	2027-01-02 09:38:37.214884	24	EXECUTED	9:c9999da42f543575ab790e76439a2679	modifyDataType columnName=PRIVATE_KEY, tableName=REALM; modifyDataType columnName=PUBLIC_KEY, tableName=REALM; modifyDataType columnName=CERTIFICATE, tableName=REALM		\N	4.25.1	\N	\N	8882716848
1.9.1	keycloak	META-INF/db2-jpa-changelog-1.9.1.xml	2027-01-02 09:38:37.216017	25	MARK_RAN	9:0d6c65c6f58732d81569e77b10ba301d	modifyDataType columnName=PRIVATE_KEY, tableName=REALM; modifyDataType columnName=CERTIFICATE, tableName=REALM		\N	4.25.1	\N	\N	8882716848
1.9.2	keycloak	META-INF/jpa-changelog-1.9.2.xml	2027-01-02 09:38:37.222011	26	EXECUTED	9:fc576660fc016ae53d2d4778d84d86d0	createIndex indexName=IDX_USER_EMAIL, tableName=USER_ENTITY; createIndex indexName=IDX_USER_ROLE_MAPPING, tableName=USER_ROLE_MAPPING; createIndex indexName=IDX_USER_GROUP_MAPPING, tableName=USER_GROUP_MEMBERSHIP; createIndex indexName=IDX_USER_CO...		\N	4.25.1	\N	\N	8882716848
authz-2.0.0	psilva@redhat.com	META-INF/jpa-changelog-authz-2.0.0.xml	2027-01-02 09:38:37.241162	27	EXECUTED	9:43ed6b0da89ff77206289e87eaa9c024	createTable tableName=RESOURCE_SERVER; addPrimaryKey constraintName=CONSTRAINT_FARS, tableName=RESOURCE_SERVER; addUniqueConstraint constraintName=UK_AU8TT6T700S9V50BU18WS5HA6, tableName=RESOURCE_SERVER; createTable tableName=RESOURCE_SERVER_RESOU...		\N	4.25.1	\N	\N	8882716848
authz-2.5.1	psilva@redhat.com	META-INF/jpa-changelog-authz-2.5.1.xml	2027-01-02 09:38:37.243238	28	EXECUTED	9:44bae577f551b3738740281eceb4ea70	update tableName=RESOURCE_SERVER_POLICY		\N	4.25.1	\N	\N	8882716848
2.1.0-KEYCLOAK-5461	bburke@redhat.com	META-INF/jpa-changelog-2.1.0.xml	2027-01-02 09:38:37.257955	29	EXECUTED	9:bd88e1f833df0420b01e114533aee5e8	createTable tableName=BROKER_LINK; createTable tableName=FED_USER_ATTRIBUTE; createTable tableName=FED_USER_CONSENT; createTable tableName=FED_USER_CONSENT_ROLE; createTable tableName=FED_USER_CONSENT_PROT_MAPPER; createTable tableName=FED_USER_CR...		\N	4.25.1	\N	\N	8882716848
2.2.0	bburke@redhat.com	META-INF/jpa-changelog-2.2.0.xml	2027-01-02 09:38:37.264106	30	EXECUTED	9:a7022af5267f019d020edfe316ef4371	addColumn tableName=ADMIN_EVENT_ENTITY; createTable tableName=CREDENTIAL_ATTRIBUTE; createTable tableName=FED_CREDENTIAL_ATTRIBUTE; modifyDataType columnName=VALUE, tableName=CREDENTIAL; addForeignKeyConstraint baseTableName=FED_CREDENTIAL_ATTRIBU...		\N	4.25.1	\N	\N	8882716848
2.3.0	bburke@redhat.com	META-INF/jpa-changelog-2.3.0.xml	2027-01-02 09:38:37.271754	31	EXECUTED	9:fc155c394040654d6a79227e56f5e25a	createTable tableName=FEDERATED_USER; addPrimaryKey constraintName=CONSTR_FEDERATED_USER, tableName=FEDERATED_USER; dropDefaultValue columnName=TOTP, tableName=USER_ENTITY; dropColumn columnName=TOTP, tableName=USER_ENTITY; addColumn tableName=IDE...		\N	4.25.1	\N	\N	8882716848
2.4.0	bburke@redhat.com	META-INF/jpa-changelog-2.4.0.xml	2027-01-02 09:38:37.27582	32	EXECUTED	9:eac4ffb2a14795e5dc7b426063e54d88	customChange		\N	4.25.1	\N	\N	8882716848
2.5.0	bburke@redhat.com	META-INF/jpa-changelog-2.5.0.xml	2027-01-02 09:38:37.279757	33	EXECUTED	9:54937c05672568c4c64fc9524c1e9462	customChange; modifyDataType columnName=USER_ID, tableName=OFFLINE_USER_SESSION		\N	4.25.1	\N	\N	8882716848
2.5.0-unicode-oracle	hmlnarik@redhat.com	META-INF/jpa-changelog-2.5.0.xml	2027-01-02 09:38:37.281095	34	MARK_RAN	9:3a32bace77c84d7678d035a7f5a8084e	modifyDataType columnName=DESCRIPTION, tableName=AUTHENTICATION_FLOW; modifyDataType columnName=DESCRIPTION, tableName=CLIENT_TEMPLATE; modifyDataType columnName=DESCRIPTION, tableName=RESOURCE_SERVER_POLICY; modifyDataType columnName=DESCRIPTION,...		\N	4.25.1	\N	\N	8882716848
2.5.0-unicode-other-dbs	hmlnarik@redhat.com	META-INF/jpa-changelog-2.5.0.xml	2027-01-02 09:38:37.290315	35	EXECUTED	9:33d72168746f81f98ae3a1e8e0ca3554	modifyDataType columnName=DESCRIPTION, tableName=AUTHENTICATION_FLOW; modifyDataType columnName=DESCRIPTION, tableName=CLIENT_TEMPLATE; modifyDataType columnName=DESCRIPTION, tableName=RESOURCE_SERVER_POLICY; modifyDataType columnName=DESCRIPTION,...		\N	4.25.1	\N	\N	8882716848
2.5.0-duplicate-email-support	slawomir@dabek.name	META-INF/jpa-changelog-2.5.0.xml	2027-01-02 09:38:37.294544	36	EXECUTED	9:61b6d3d7a4c0e0024b0c839da283da0c	addColumn tableName=REALM		\N	4.25.1	\N	\N	8882716848
2.5.0-unique-group-names	hmlnarik@redhat.com	META-INF/jpa-changelog-2.5.0.xml	2027-01-02 09:38:37.297179	37	EXECUTED	9:8dcac7bdf7378e7d823cdfddebf72fda	addUniqueConstraint constraintName=SIBLING_NAMES, tableName=KEYCLOAK_GROUP		\N	4.25.1	\N	\N	8882716848
2.5.1	bburke@redhat.com	META-INF/jpa-changelog-2.5.1.xml	2027-01-02 09:38:37.299585	38	EXECUTED	9:a2b870802540cb3faa72098db5388af3	addColumn tableName=FED_USER_CONSENT		\N	4.25.1	\N	\N	8882716848
3.0.0	bburke@redhat.com	META-INF/jpa-changelog-3.0.0.xml	2027-01-02 09:38:37.302307	39	EXECUTED	9:132a67499ba24bcc54fb5cbdcfe7e4c0	addColumn tableName=IDENTITY_PROVIDER		\N	4.25.1	\N	\N	8882716848
3.2.0-fix	keycloak	META-INF/jpa-changelog-3.2.0.xml	2027-01-02 09:38:37.303294	40	MARK_RAN	9:938f894c032f5430f2b0fafb1a243462	addNotNullConstraint columnName=REALM_ID, tableName=CLIENT_INITIAL_ACCESS		\N	4.25.1	\N	\N	8882716848
3.2.0-fix-with-keycloak-5416	keycloak	META-INF/jpa-changelog-3.2.0.xml	2027-01-02 09:38:37.304916	41	MARK_RAN	9:845c332ff1874dc5d35974b0babf3006	dropIndex indexName=IDX_CLIENT_INIT_ACC_REALM, tableName=CLIENT_INITIAL_ACCESS; addNotNullConstraint columnName=REALM_ID, tableName=CLIENT_INITIAL_ACCESS; createIndex indexName=IDX_CLIENT_INIT_ACC_REALM, tableName=CLIENT_INITIAL_ACCESS		\N	4.25.1	\N	\N	8882716848
3.2.0-fix-offline-sessions	hmlnarik	META-INF/jpa-changelog-3.2.0.xml	2027-01-02 09:38:37.307915	42	EXECUTED	9:fc86359c079781adc577c5a217e4d04c	customChange		\N	4.25.1	\N	\N	8882716848
3.2.0-fixed	keycloak	META-INF/jpa-changelog-3.2.0.xml	2027-01-02 09:38:37.326408	43	EXECUTED	9:59a64800e3c0d09b825f8a3b444fa8f4	addColumn tableName=REALM; dropPrimaryKey constraintName=CONSTRAINT_OFFL_CL_SES_PK2, tableName=OFFLINE_CLIENT_SESSION; dropColumn columnName=CLIENT_SESSION_ID, tableName=OFFLINE_CLIENT_SESSION; addPrimaryKey constraintName=CONSTRAINT_OFFL_CL_SES_P...		\N	4.25.1	\N	\N	8882716848
3.3.0	keycloak	META-INF/jpa-changelog-3.3.0.xml	2027-01-02 09:38:37.32938	44	EXECUTED	9:d48d6da5c6ccf667807f633fe489ce88	addColumn tableName=USER_ENTITY		\N	4.25.1	\N	\N	8882716848
authz-3.4.0.CR1-resource-server-pk-change-part1	glavoie@gmail.com	META-INF/jpa-changelog-authz-3.4.0.CR1.xml	2027-01-02 09:38:37.332185	45	EXECUTED	9:dde36f7973e80d71fceee683bc5d2951	addColumn tableName=RESOURCE_SERVER_POLICY; addColumn tableName=RESOURCE_SERVER_RESOURCE; addColumn tableName=RESOURCE_SERVER_SCOPE		\N	4.25.1	\N	\N	8882716848
authz-3.4.0.CR1-resource-server-pk-change-part2-KEYCLOAK-6095	hmlnarik@redhat.com	META-INF/jpa-changelog-authz-3.4.0.CR1.xml	2027-01-02 09:38:37.334984	46	EXECUTED	9:b855e9b0a406b34fa323235a0cf4f640	customChange		\N	4.25.1	\N	\N	8882716848
authz-3.4.0.CR1-resource-server-pk-change-part3-fixed	glavoie@gmail.com	META-INF/jpa-changelog-authz-3.4.0.CR1.xml	2027-01-02 09:38:37.336178	47	MARK_RAN	9:51abbacd7b416c50c4421a8cabf7927e	dropIndex indexName=IDX_RES_SERV_POL_RES_SERV, tableName=RESOURCE_SERVER_POLICY; dropIndex indexName=IDX_RES_SRV_RES_RES_SRV, tableName=RESOURCE_SERVER_RESOURCE; dropIndex indexName=IDX_RES_SRV_SCOPE_RES_SRV, tableName=RESOURCE_SERVER_SCOPE		\N	4.25.1	\N	\N	8882716848
authz-3.4.0.CR1-resource-server-pk-change-part3-fixed-nodropindex	glavoie@gmail.com	META-INF/jpa-changelog-authz-3.4.0.CR1.xml	2027-01-02 09:38:37.347203	48	EXECUTED	9:bdc99e567b3398bac83263d375aad143	addNotNullConstraint columnName=RESOURCE_SERVER_CLIENT_ID, tableName=RESOURCE_SERVER_POLICY; addNotNullConstraint columnName=RESOURCE_SERVER_CLIENT_ID, tableName=RESOURCE_SERVER_RESOURCE; addNotNullConstraint columnName=RESOURCE_SERVER_CLIENT_ID, ...		\N	4.25.1	\N	\N	8882716848
authn-3.4.0.CR1-refresh-token-max-reuse	glavoie@gmail.com	META-INF/jpa-changelog-authz-3.4.0.CR1.xml	2027-01-02 09:38:37.350015	49	EXECUTED	9:d198654156881c46bfba39abd7769e69	addColumn tableName=REALM		\N	4.25.1	\N	\N	8882716848
3.4.0	keycloak	META-INF/jpa-changelog-3.4.0.xml	2027-01-02 09:38:37.358678	50	EXECUTED	9:cfdd8736332ccdd72c5256ccb42335db	addPrimaryKey constraintName=CONSTRAINT_REALM_DEFAULT_ROLES, tableName=REALM_DEFAULT_ROLES; addPrimaryKey constraintName=CONSTRAINT_COMPOSITE_ROLE, tableName=COMPOSITE_ROLE; addPrimaryKey constraintName=CONSTR_REALM_DEFAULT_GROUPS, tableName=REALM...		\N	4.25.1	\N	\N	8882716848
3.4.0-KEYCLOAK-5230	hmlnarik@redhat.com	META-INF/jpa-changelog-3.4.0.xml	2027-01-02 09:38:37.364748	51	EXECUTED	9:7c84de3d9bd84d7f077607c1a4dcb714	createIndex indexName=IDX_FU_ATTRIBUTE, tableName=FED_USER_ATTRIBUTE; createIndex indexName=IDX_FU_CONSENT, tableName=FED_USER_CONSENT; createIndex indexName=IDX_FU_CONSENT_RU, tableName=FED_USER_CONSENT; createIndex indexName=IDX_FU_CREDENTIAL, t...		\N	4.25.1	\N	\N	8882716848
3.4.1	psilva@redhat.com	META-INF/jpa-changelog-3.4.1.xml	2027-01-02 09:38:37.366969	52	EXECUTED	9:5a6bb36cbefb6a9d6928452c0852af2d	modifyDataType columnName=VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
3.4.2	keycloak	META-INF/jpa-changelog-3.4.2.xml	2027-01-02 09:38:37.368399	53	EXECUTED	9:8f23e334dbc59f82e0a328373ca6ced0	update tableName=REALM		\N	4.25.1	\N	\N	8882716848
3.4.2-KEYCLOAK-5172	mkanis@redhat.com	META-INF/jpa-changelog-3.4.2.xml	2027-01-02 09:38:37.369871	54	EXECUTED	9:9156214268f09d970cdf0e1564d866af	update tableName=CLIENT		\N	4.25.1	\N	\N	8882716848
4.0.0-KEYCLOAK-6335	bburke@redhat.com	META-INF/jpa-changelog-4.0.0.xml	2027-01-02 09:38:37.373692	55	EXECUTED	9:db806613b1ed154826c02610b7dbdf74	createTable tableName=CLIENT_AUTH_FLOW_BINDINGS; addPrimaryKey constraintName=C_CLI_FLOW_BIND, tableName=CLIENT_AUTH_FLOW_BINDINGS		\N	4.25.1	\N	\N	8882716848
4.0.0-CLEANUP-UNUSED-TABLE	bburke@redhat.com	META-INF/jpa-changelog-4.0.0.xml	2027-01-02 09:38:37.377591	56	EXECUTED	9:229a041fb72d5beac76bb94a5fa709de	dropTable tableName=CLIENT_IDENTITY_PROV_MAPPING		\N	4.25.1	\N	\N	8882716848
4.0.0-KEYCLOAK-6228	bburke@redhat.com	META-INF/jpa-changelog-4.0.0.xml	2027-01-02 09:38:37.384237	57	EXECUTED	9:079899dade9c1e683f26b2aa9ca6ff04	dropUniqueConstraint constraintName=UK_JKUWUVD56ONTGSUHOGM8UEWRT, tableName=USER_CONSENT; dropNotNullConstraint columnName=CLIENT_ID, tableName=USER_CONSENT; addColumn tableName=USER_CONSENT; addUniqueConstraint constraintName=UK_JKUWUVD56ONTGSUHO...		\N	4.25.1	\N	\N	8882716848
4.0.0-KEYCLOAK-5579-fixed	mposolda@redhat.com	META-INF/jpa-changelog-4.0.0.xml	2027-01-02 09:38:37.414621	58	EXECUTED	9:139b79bcbbfe903bb1c2d2a4dbf001d9	dropForeignKeyConstraint baseTableName=CLIENT_TEMPLATE_ATTRIBUTES, constraintName=FK_CL_TEMPL_ATTR_TEMPL; renameTable newTableName=CLIENT_SCOPE_ATTRIBUTES, oldTableName=CLIENT_TEMPLATE_ATTRIBUTES; renameColumn newColumnName=SCOPE_ID, oldColumnName...		\N	4.25.1	\N	\N	8882716848
authz-4.0.0.CR1	psilva@redhat.com	META-INF/jpa-changelog-authz-4.0.0.CR1.xml	2027-01-02 09:38:37.422847	59	EXECUTED	9:b55738ad889860c625ba2bf483495a04	createTable tableName=RESOURCE_SERVER_PERM_TICKET; addPrimaryKey constraintName=CONSTRAINT_FAPMT, tableName=RESOURCE_SERVER_PERM_TICKET; addForeignKeyConstraint baseTableName=RESOURCE_SERVER_PERM_TICKET, constraintName=FK_FRSRHO213XCX4WNKOG82SSPMT...		\N	4.25.1	\N	\N	8882716848
authz-4.0.0.Beta3	psilva@redhat.com	META-INF/jpa-changelog-authz-4.0.0.Beta3.xml	2027-01-02 09:38:37.426072	60	EXECUTED	9:e0057eac39aa8fc8e09ac6cfa4ae15fe	addColumn tableName=RESOURCE_SERVER_POLICY; addColumn tableName=RESOURCE_SERVER_PERM_TICKET; addForeignKeyConstraint baseTableName=RESOURCE_SERVER_PERM_TICKET, constraintName=FK_FRSRPO2128CX4WNKOG82SSRFY, referencedTableName=RESOURCE_SERVER_POLICY		\N	4.25.1	\N	\N	8882716848
authz-4.2.0.Final	mhajas@redhat.com	META-INF/jpa-changelog-authz-4.2.0.Final.xml	2027-01-02 09:38:37.430358	61	EXECUTED	9:42a33806f3a0443fe0e7feeec821326c	createTable tableName=RESOURCE_URIS; addForeignKeyConstraint baseTableName=RESOURCE_URIS, constraintName=FK_RESOURCE_SERVER_URIS, referencedTableName=RESOURCE_SERVER_RESOURCE; customChange; dropColumn columnName=URI, tableName=RESOURCE_SERVER_RESO...		\N	4.25.1	\N	\N	8882716848
authz-4.2.0.Final-KEYCLOAK-9944	hmlnarik@redhat.com	META-INF/jpa-changelog-authz-4.2.0.Final.xml	2027-01-02 09:38:37.432966	62	EXECUTED	9:9968206fca46eecc1f51db9c024bfe56	addPrimaryKey constraintName=CONSTRAINT_RESOUR_URIS_PK, tableName=RESOURCE_URIS		\N	4.25.1	\N	\N	8882716848
4.2.0-KEYCLOAK-6313	wadahiro@gmail.com	META-INF/jpa-changelog-4.2.0.xml	2027-01-02 09:38:37.435147	63	EXECUTED	9:92143a6daea0a3f3b8f598c97ce55c3d	addColumn tableName=REQUIRED_ACTION_PROVIDER		\N	4.25.1	\N	\N	8882716848
4.3.0-KEYCLOAK-7984	wadahiro@gmail.com	META-INF/jpa-changelog-4.3.0.xml	2027-01-02 09:38:37.436564	64	EXECUTED	9:82bab26a27195d889fb0429003b18f40	update tableName=REQUIRED_ACTION_PROVIDER		\N	4.25.1	\N	\N	8882716848
4.6.0-KEYCLOAK-7950	psilva@redhat.com	META-INF/jpa-changelog-4.6.0.xml	2027-01-02 09:38:37.437912	65	EXECUTED	9:e590c88ddc0b38b0ae4249bbfcb5abc3	update tableName=RESOURCE_SERVER_RESOURCE		\N	4.25.1	\N	\N	8882716848
4.6.0-KEYCLOAK-8377	keycloak	META-INF/jpa-changelog-4.6.0.xml	2027-01-02 09:38:37.441932	66	EXECUTED	9:5c1f475536118dbdc38d5d7977950cc0	createTable tableName=ROLE_ATTRIBUTE; addPrimaryKey constraintName=CONSTRAINT_ROLE_ATTRIBUTE_PK, tableName=ROLE_ATTRIBUTE; addForeignKeyConstraint baseTableName=ROLE_ATTRIBUTE, constraintName=FK_ROLE_ATTRIBUTE_ID, referencedTableName=KEYCLOAK_ROLE...		\N	4.25.1	\N	\N	8882716848
4.6.0-KEYCLOAK-8555	gideonray@gmail.com	META-INF/jpa-changelog-4.6.0.xml	2027-01-02 09:38:37.444171	67	EXECUTED	9:e7c9f5f9c4d67ccbbcc215440c718a17	createIndex indexName=IDX_COMPONENT_PROVIDER_TYPE, tableName=COMPONENT		\N	4.25.1	\N	\N	8882716848
4.7.0-KEYCLOAK-1267	sguilhen@redhat.com	META-INF/jpa-changelog-4.7.0.xml	2027-01-02 09:38:37.446751	68	EXECUTED	9:88e0bfdda924690d6f4e430c53447dd5	addColumn tableName=REALM		\N	4.25.1	\N	\N	8882716848
4.7.0-KEYCLOAK-7275	keycloak	META-INF/jpa-changelog-4.7.0.xml	2027-01-02 09:38:37.451282	69	EXECUTED	9:f53177f137e1c46b6a88c59ec1cb5218	renameColumn newColumnName=CREATED_ON, oldColumnName=LAST_SESSION_REFRESH, tableName=OFFLINE_USER_SESSION; addNotNullConstraint columnName=CREATED_ON, tableName=OFFLINE_USER_SESSION; addColumn tableName=OFFLINE_USER_SESSION; customChange; createIn...		\N	4.25.1	\N	\N	8882716848
4.8.0-KEYCLOAK-8835	sguilhen@redhat.com	META-INF/jpa-changelog-4.8.0.xml	2027-01-02 09:38:37.45395	70	EXECUTED	9:a74d33da4dc42a37ec27121580d1459f	addNotNullConstraint columnName=SSO_MAX_LIFESPAN_REMEMBER_ME, tableName=REALM; addNotNullConstraint columnName=SSO_IDLE_TIMEOUT_REMEMBER_ME, tableName=REALM		\N	4.25.1	\N	\N	8882716848
authz-7.0.0-KEYCLOAK-10443	psilva@redhat.com	META-INF/jpa-changelog-authz-7.0.0.xml	2027-01-02 09:38:37.4563	71	EXECUTED	9:fd4ade7b90c3b67fae0bfcfcb42dfb5f	addColumn tableName=RESOURCE_SERVER		\N	4.25.1	\N	\N	8882716848
8.0.0-adding-credential-columns	keycloak	META-INF/jpa-changelog-8.0.0.xml	2027-01-02 09:38:37.459501	72	EXECUTED	9:aa072ad090bbba210d8f18781b8cebf4	addColumn tableName=CREDENTIAL; addColumn tableName=FED_USER_CREDENTIAL		\N	4.25.1	\N	\N	8882716848
8.0.0-updating-credential-data-not-oracle-fixed	keycloak	META-INF/jpa-changelog-8.0.0.xml	2027-01-02 09:38:37.462069	73	EXECUTED	9:1ae6be29bab7c2aa376f6983b932be37	update tableName=CREDENTIAL; update tableName=CREDENTIAL; update tableName=CREDENTIAL; update tableName=FED_USER_CREDENTIAL; update tableName=FED_USER_CREDENTIAL; update tableName=FED_USER_CREDENTIAL		\N	4.25.1	\N	\N	8882716848
8.0.0-updating-credential-data-oracle-fixed	keycloak	META-INF/jpa-changelog-8.0.0.xml	2027-01-02 09:38:37.463271	74	MARK_RAN	9:14706f286953fc9a25286dbd8fb30d97	update tableName=CREDENTIAL; update tableName=CREDENTIAL; update tableName=CREDENTIAL; update tableName=FED_USER_CREDENTIAL; update tableName=FED_USER_CREDENTIAL; update tableName=FED_USER_CREDENTIAL		\N	4.25.1	\N	\N	8882716848
8.0.0-credential-cleanup-fixed	keycloak	META-INF/jpa-changelog-8.0.0.xml	2027-01-02 09:38:37.470054	75	EXECUTED	9:2b9cc12779be32c5b40e2e67711a218b	dropDefaultValue columnName=COUNTER, tableName=CREDENTIAL; dropDefaultValue columnName=DIGITS, tableName=CREDENTIAL; dropDefaultValue columnName=PERIOD, tableName=CREDENTIAL; dropDefaultValue columnName=ALGORITHM, tableName=CREDENTIAL; dropColumn ...		\N	4.25.1	\N	\N	8882716848
8.0.0-resource-tag-support	keycloak	META-INF/jpa-changelog-8.0.0.xml	2027-01-02 09:38:37.473757	76	EXECUTED	9:91fa186ce7a5af127a2d7a91ee083cc5	addColumn tableName=MIGRATION_MODEL; createIndex indexName=IDX_UPDATE_TIME, tableName=MIGRATION_MODEL		\N	4.25.1	\N	\N	8882716848
9.0.0-always-display-client	keycloak	META-INF/jpa-changelog-9.0.0.xml	2027-01-02 09:38:37.476242	77	EXECUTED	9:6335e5c94e83a2639ccd68dd24e2e5ad	addColumn tableName=CLIENT		\N	4.25.1	\N	\N	8882716848
9.0.0-drop-constraints-for-column-increase	keycloak	META-INF/jpa-changelog-9.0.0.xml	2027-01-02 09:38:37.477223	78	MARK_RAN	9:6bdb5658951e028bfe16fa0a8228b530	dropUniqueConstraint constraintName=UK_FRSR6T700S9V50BU18WS5PMT, tableName=RESOURCE_SERVER_PERM_TICKET; dropUniqueConstraint constraintName=UK_FRSR6T700S9V50BU18WS5HA6, tableName=RESOURCE_SERVER_RESOURCE; dropPrimaryKey constraintName=CONSTRAINT_O...		\N	4.25.1	\N	\N	8882716848
9.0.0-increase-column-size-federated-fk	keycloak	META-INF/jpa-changelog-9.0.0.xml	2027-01-02 09:38:37.484196	79	EXECUTED	9:d5bc15a64117ccad481ce8792d4c608f	modifyDataType columnName=CLIENT_ID, tableName=FED_USER_CONSENT; modifyDataType columnName=CLIENT_REALM_CONSTRAINT, tableName=KEYCLOAK_ROLE; modifyDataType columnName=OWNER, tableName=RESOURCE_SERVER_POLICY; modifyDataType columnName=CLIENT_ID, ta...		\N	4.25.1	\N	\N	8882716848
9.0.0-recreate-constraints-after-column-increase	keycloak	META-INF/jpa-changelog-9.0.0.xml	2027-01-02 09:38:37.485518	80	MARK_RAN	9:077cba51999515f4d3e7ad5619ab592c	addNotNullConstraint columnName=CLIENT_ID, tableName=OFFLINE_CLIENT_SESSION; addNotNullConstraint columnName=OWNER, tableName=RESOURCE_SERVER_PERM_TICKET; addNotNullConstraint columnName=REQUESTER, tableName=RESOURCE_SERVER_PERM_TICKET; addNotNull...		\N	4.25.1	\N	\N	8882716848
9.0.1-add-index-to-client.client_id	keycloak	META-INF/jpa-changelog-9.0.1.xml	2027-01-02 09:38:37.488502	81	EXECUTED	9:be969f08a163bf47c6b9e9ead8ac2afb	createIndex indexName=IDX_CLIENT_ID, tableName=CLIENT		\N	4.25.1	\N	\N	8882716848
9.0.1-KEYCLOAK-12579-drop-constraints	keycloak	META-INF/jpa-changelog-9.0.1.xml	2027-01-02 09:38:37.48956	82	MARK_RAN	9:6d3bb4408ba5a72f39bd8a0b301ec6e3	dropUniqueConstraint constraintName=SIBLING_NAMES, tableName=KEYCLOAK_GROUP		\N	4.25.1	\N	\N	8882716848
9.0.1-KEYCLOAK-12579-add-not-null-constraint	keycloak	META-INF/jpa-changelog-9.0.1.xml	2027-01-02 09:38:37.492001	83	EXECUTED	9:966bda61e46bebf3cc39518fbed52fa7	addNotNullConstraint columnName=PARENT_GROUP, tableName=KEYCLOAK_GROUP		\N	4.25.1	\N	\N	8882716848
9.0.1-KEYCLOAK-12579-recreate-constraints	keycloak	META-INF/jpa-changelog-9.0.1.xml	2027-01-02 09:38:37.49318	84	MARK_RAN	9:8dcac7bdf7378e7d823cdfddebf72fda	addUniqueConstraint constraintName=SIBLING_NAMES, tableName=KEYCLOAK_GROUP		\N	4.25.1	\N	\N	8882716848
9.0.1-add-index-to-events	keycloak	META-INF/jpa-changelog-9.0.1.xml	2027-01-02 09:38:37.495986	85	EXECUTED	9:7d93d602352a30c0c317e6a609b56599	createIndex indexName=IDX_EVENT_TIME, tableName=EVENT_ENTITY		\N	4.25.1	\N	\N	8882716848
map-remove-ri	keycloak	META-INF/jpa-changelog-11.0.0.xml	2027-01-02 09:38:37.499091	86	EXECUTED	9:71c5969e6cdd8d7b6f47cebc86d37627	dropForeignKeyConstraint baseTableName=REALM, constraintName=FK_TRAF444KK6QRKMS7N56AIWQ5Y; dropForeignKeyConstraint baseTableName=KEYCLOAK_ROLE, constraintName=FK_KJHO5LE2C0RAL09FL8CM9WFW9		\N	4.25.1	\N	\N	8882716848
map-remove-ri	keycloak	META-INF/jpa-changelog-12.0.0.xml	2027-01-02 09:38:37.504006	87	EXECUTED	9:a9ba7d47f065f041b7da856a81762021	dropForeignKeyConstraint baseTableName=REALM_DEFAULT_GROUPS, constraintName=FK_DEF_GROUPS_GROUP; dropForeignKeyConstraint baseTableName=REALM_DEFAULT_ROLES, constraintName=FK_H4WPD7W4HSOOLNI3H0SW7BTJE; dropForeignKeyConstraint baseTableName=CLIENT...		\N	4.25.1	\N	\N	8882716848
12.1.0-add-realm-localization-table	keycloak	META-INF/jpa-changelog-12.0.0.xml	2027-01-02 09:38:37.508916	88	EXECUTED	9:fffabce2bc01e1a8f5110d5278500065	createTable tableName=REALM_LOCALIZATIONS; addPrimaryKey tableName=REALM_LOCALIZATIONS		\N	4.25.1	\N	\N	8882716848
default-roles	keycloak	META-INF/jpa-changelog-13.0.0.xml	2027-01-02 09:38:37.513593	89	EXECUTED	9:fa8a5b5445e3857f4b010bafb5009957	addColumn tableName=REALM; customChange		\N	4.25.1	\N	\N	8882716848
default-roles-cleanup	keycloak	META-INF/jpa-changelog-13.0.0.xml	2027-01-02 09:38:37.517618	90	EXECUTED	9:67ac3241df9a8582d591c5ed87125f39	dropTable tableName=REALM_DEFAULT_ROLES; dropTable tableName=CLIENT_DEFAULT_ROLES		\N	4.25.1	\N	\N	8882716848
13.0.0-KEYCLOAK-16844	keycloak	META-INF/jpa-changelog-13.0.0.xml	2027-01-02 09:38:37.520986	91	EXECUTED	9:ad1194d66c937e3ffc82386c050ba089	createIndex indexName=IDX_OFFLINE_USS_PRELOAD, tableName=OFFLINE_USER_SESSION		\N	4.25.1	\N	\N	8882716848
map-remove-ri-13.0.0	keycloak	META-INF/jpa-changelog-13.0.0.xml	2027-01-02 09:38:37.526943	92	EXECUTED	9:d9be619d94af5a2f5d07b9f003543b91	dropForeignKeyConstraint baseTableName=DEFAULT_CLIENT_SCOPE, constraintName=FK_R_DEF_CLI_SCOPE_SCOPE; dropForeignKeyConstraint baseTableName=CLIENT_SCOPE_CLIENT, constraintName=FK_C_CLI_SCOPE_SCOPE; dropForeignKeyConstraint baseTableName=CLIENT_SC...		\N	4.25.1	\N	\N	8882716848
13.0.0-KEYCLOAK-17992-drop-constraints	keycloak	META-INF/jpa-changelog-13.0.0.xml	2027-01-02 09:38:37.528555	93	MARK_RAN	9:544d201116a0fcc5a5da0925fbbc3bde	dropPrimaryKey constraintName=C_CLI_SCOPE_BIND, tableName=CLIENT_SCOPE_CLIENT; dropIndex indexName=IDX_CLSCOPE_CL, tableName=CLIENT_SCOPE_CLIENT; dropIndex indexName=IDX_CL_CLSCOPE, tableName=CLIENT_SCOPE_CLIENT		\N	4.25.1	\N	\N	8882716848
13.0.0-increase-column-size-federated	keycloak	META-INF/jpa-changelog-13.0.0.xml	2027-01-02 09:38:37.536506	94	EXECUTED	9:43c0c1055b6761b4b3e89de76d612ccf	modifyDataType columnName=CLIENT_ID, tableName=CLIENT_SCOPE_CLIENT; modifyDataType columnName=SCOPE_ID, tableName=CLIENT_SCOPE_CLIENT		\N	4.25.1	\N	\N	8882716848
13.0.0-KEYCLOAK-17992-recreate-constraints	keycloak	META-INF/jpa-changelog-13.0.0.xml	2027-01-02 09:38:37.538106	95	MARK_RAN	9:8bd711fd0330f4fe980494ca43ab1139	addNotNullConstraint columnName=CLIENT_ID, tableName=CLIENT_SCOPE_CLIENT; addNotNullConstraint columnName=SCOPE_ID, tableName=CLIENT_SCOPE_CLIENT; addPrimaryKey constraintName=C_CLI_SCOPE_BIND, tableName=CLIENT_SCOPE_CLIENT; createIndex indexName=...		\N	4.25.1	\N	\N	8882716848
json-string-accomodation-fixed	keycloak	META-INF/jpa-changelog-13.0.0.xml	2027-01-02 09:38:37.541872	96	EXECUTED	9:e07d2bc0970c348bb06fb63b1f82ddbf	addColumn tableName=REALM_ATTRIBUTE; update tableName=REALM_ATTRIBUTE; dropColumn columnName=VALUE, tableName=REALM_ATTRIBUTE; renameColumn newColumnName=VALUE, oldColumnName=VALUE_NEW, tableName=REALM_ATTRIBUTE		\N	4.25.1	\N	\N	8882716848
14.0.0-KEYCLOAK-11019	keycloak	META-INF/jpa-changelog-14.0.0.xml	2027-01-02 09:38:37.546382	97	EXECUTED	9:24fb8611e97f29989bea412aa38d12b7	createIndex indexName=IDX_OFFLINE_CSS_PRELOAD, tableName=OFFLINE_CLIENT_SESSION; createIndex indexName=IDX_OFFLINE_USS_BY_USER, tableName=OFFLINE_USER_SESSION; createIndex indexName=IDX_OFFLINE_USS_BY_USERSESS, tableName=OFFLINE_USER_SESSION		\N	4.25.1	\N	\N	8882716848
14.0.0-KEYCLOAK-18286	keycloak	META-INF/jpa-changelog-14.0.0.xml	2027-01-02 09:38:37.547928	98	MARK_RAN	9:259f89014ce2506ee84740cbf7163aa7	createIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
14.0.0-KEYCLOAK-18286-revert	keycloak	META-INF/jpa-changelog-14.0.0.xml	2027-01-02 09:38:37.552924	99	MARK_RAN	9:04baaf56c116ed19951cbc2cca584022	dropIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
14.0.0-KEYCLOAK-18286-supported-dbs	keycloak	META-INF/jpa-changelog-14.0.0.xml	2027-01-02 09:38:37.559206	100	EXECUTED	9:60ca84a0f8c94ec8c3504a5a3bc88ee8	createIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
14.0.0-KEYCLOAK-18286-unsupported-dbs	keycloak	META-INF/jpa-changelog-14.0.0.xml	2027-01-02 09:38:37.560718	101	MARK_RAN	9:d3d977031d431db16e2c181ce49d73e9	createIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
KEYCLOAK-17267-add-index-to-user-attributes	keycloak	META-INF/jpa-changelog-14.0.0.xml	2027-01-02 09:38:37.563532	102	EXECUTED	9:0b305d8d1277f3a89a0a53a659ad274c	createIndex indexName=IDX_USER_ATTRIBUTE_NAME, tableName=USER_ATTRIBUTE		\N	4.25.1	\N	\N	8882716848
KEYCLOAK-18146-add-saml-art-binding-identifier	keycloak	META-INF/jpa-changelog-14.0.0.xml	2027-01-02 09:38:37.566236	103	EXECUTED	9:2c374ad2cdfe20e2905a84c8fac48460	customChange		\N	4.25.1	\N	\N	8882716848
15.0.0-KEYCLOAK-18467	keycloak	META-INF/jpa-changelog-15.0.0.xml	2027-01-02 09:38:37.579563	104	EXECUTED	9:47a760639ac597360a8219f5b768b4de	addColumn tableName=REALM_LOCALIZATIONS; update tableName=REALM_LOCALIZATIONS; dropColumn columnName=TEXTS, tableName=REALM_LOCALIZATIONS; renameColumn newColumnName=TEXTS, oldColumnName=TEXTS_NEW, tableName=REALM_LOCALIZATIONS; addNotNullConstrai...		\N	4.25.1	\N	\N	8882716848
17.0.0-9562	keycloak	META-INF/jpa-changelog-17.0.0.xml	2027-01-02 09:38:37.583159	105	EXECUTED	9:a6272f0576727dd8cad2522335f5d99e	createIndex indexName=IDX_USER_SERVICE_ACCOUNT, tableName=USER_ENTITY		\N	4.25.1	\N	\N	8882716848
18.0.0-10625-IDX_ADMIN_EVENT_TIME	keycloak	META-INF/jpa-changelog-18.0.0.xml	2027-01-02 09:38:37.585692	106	EXECUTED	9:015479dbd691d9cc8669282f4828c41d	createIndex indexName=IDX_ADMIN_EVENT_TIME, tableName=ADMIN_EVENT_ENTITY		\N	4.25.1	\N	\N	8882716848
18.0.15-30992-index-consent	keycloak	META-INF/jpa-changelog-18.0.15.xml	2027-01-02 09:38:37.589576	107	EXECUTED	9:80071ede7a05604b1f4906f3bf3b00f0	createIndex indexName=IDX_USCONSENT_SCOPE_ID, tableName=USER_CONSENT_CLIENT_SCOPE		\N	4.25.1	\N	\N	8882716848
19.0.0-10135	keycloak	META-INF/jpa-changelog-19.0.0.xml	2027-01-02 09:38:37.592127	108	EXECUTED	9:9518e495fdd22f78ad6425cc30630221	customChange		\N	4.25.1	\N	\N	8882716848
20.0.0-12964-supported-dbs	keycloak	META-INF/jpa-changelog-20.0.0.xml	2027-01-02 09:38:37.59463	109	EXECUTED	9:e5f243877199fd96bcc842f27a1656ac	createIndex indexName=IDX_GROUP_ATT_BY_NAME_VALUE, tableName=GROUP_ATTRIBUTE		\N	4.25.1	\N	\N	8882716848
20.0.0-12964-unsupported-dbs	keycloak	META-INF/jpa-changelog-20.0.0.xml	2027-01-02 09:38:37.595798	110	MARK_RAN	9:1a6fcaa85e20bdeae0a9ce49b41946a5	createIndex indexName=IDX_GROUP_ATT_BY_NAME_VALUE, tableName=GROUP_ATTRIBUTE		\N	4.25.1	\N	\N	8882716848
client-attributes-string-accomodation-fixed	keycloak	META-INF/jpa-changelog-20.0.0.xml	2027-01-02 09:38:37.601116	111	EXECUTED	9:3f332e13e90739ed0c35b0b25b7822ca	addColumn tableName=CLIENT_ATTRIBUTES; update tableName=CLIENT_ATTRIBUTES; dropColumn columnName=VALUE, tableName=CLIENT_ATTRIBUTES; renameColumn newColumnName=VALUE, oldColumnName=VALUE_NEW, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
21.0.2-17277	keycloak	META-INF/jpa-changelog-21.0.2.xml	2027-01-02 09:38:37.603557	112	EXECUTED	9:7ee1f7a3fb8f5588f171fb9a6ab623c0	customChange		\N	4.25.1	\N	\N	8882716848
21.1.0-19404	keycloak	META-INF/jpa-changelog-21.1.0.xml	2027-01-02 09:38:37.60852	113	EXECUTED	9:3d7e830b52f33676b9d64f7f2b2ea634	modifyDataType columnName=DECISION_STRATEGY, tableName=RESOURCE_SERVER_POLICY; modifyDataType columnName=LOGIC, tableName=RESOURCE_SERVER_POLICY; modifyDataType columnName=POLICY_ENFORCE_MODE, tableName=RESOURCE_SERVER		\N	4.25.1	\N	\N	8882716848
21.1.0-19404-2	keycloak	META-INF/jpa-changelog-21.1.0.xml	2027-01-02 09:38:37.610143	114	MARK_RAN	9:627d032e3ef2c06c0e1f73d2ae25c26c	addColumn tableName=RESOURCE_SERVER_POLICY; update tableName=RESOURCE_SERVER_POLICY; dropColumn columnName=DECISION_STRATEGY, tableName=RESOURCE_SERVER_POLICY; renameColumn newColumnName=DECISION_STRATEGY, oldColumnName=DECISION_STRATEGY_NEW, tabl...		\N	4.25.1	\N	\N	8882716848
22.0.0-17484-updated	keycloak	META-INF/jpa-changelog-22.0.0.xml	2027-01-02 09:38:37.61354	115	EXECUTED	9:90af0bfd30cafc17b9f4d6eccd92b8b3	customChange		\N	4.25.1	\N	\N	8882716848
22.0.5-24031	keycloak	META-INF/jpa-changelog-22.0.0.xml	2027-01-02 09:38:37.614705	116	MARK_RAN	9:a60d2d7b315ec2d3eba9e2f145f9df28	customChange		\N	4.25.1	\N	\N	8882716848
23.0.0-12062	keycloak	META-INF/jpa-changelog-23.0.0.xml	2027-01-02 09:38:37.617764	117	EXECUTED	9:2168fbe728fec46ae9baf15bf80927b8	addColumn tableName=COMPONENT_CONFIG; update tableName=COMPONENT_CONFIG; dropColumn columnName=VALUE, tableName=COMPONENT_CONFIG; renameColumn newColumnName=VALUE, oldColumnName=VALUE_NEW, tableName=COMPONENT_CONFIG		\N	4.25.1	\N	\N	8882716848
23.0.0-17258	keycloak	META-INF/jpa-changelog-23.0.0.xml	2027-01-02 09:38:37.619934	118	EXECUTED	9:36506d679a83bbfda85a27ea1864dca8	addColumn tableName=EVENT_ENTITY		\N	4.25.1	\N	\N	8882716848
24.0.0-9758	keycloak	META-INF/jpa-changelog-24.0.0.xml	2027-01-02 09:38:37.628376	119	EXECUTED	9:502c557a5189f600f0f445a9b49ebbce	addColumn tableName=USER_ATTRIBUTE; addColumn tableName=FED_USER_ATTRIBUTE; createIndex indexName=USER_ATTR_LONG_VALUES, tableName=USER_ATTRIBUTE; createIndex indexName=FED_USER_ATTR_LONG_VALUES, tableName=FED_USER_ATTRIBUTE; createIndex indexName...		\N	4.25.1	\N	\N	8882716848
24.0.0-9758-2	keycloak	META-INF/jpa-changelog-24.0.0.xml	2027-01-02 09:38:37.630814	120	EXECUTED	9:bf0fdee10afdf597a987adbf291db7b2	customChange		\N	4.25.1	\N	\N	8882716848
24.0.0-26618-drop-index-if-present	keycloak	META-INF/jpa-changelog-24.0.0.xml	2027-01-02 09:38:37.633115	121	MARK_RAN	9:04baaf56c116ed19951cbc2cca584022	dropIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
24.0.0-26618-reindex	keycloak	META-INF/jpa-changelog-24.0.0.xml	2027-01-02 09:38:37.635955	122	EXECUTED	9:08707c0f0db1cef6b352db03a60edc7f	createIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
24.0.2-27228	keycloak	META-INF/jpa-changelog-24.0.2.xml	2027-01-02 09:38:37.638494	123	EXECUTED	9:eaee11f6b8aa25d2cc6a84fb86fc6238	customChange		\N	4.25.1	\N	\N	8882716848
24.0.2-27967-drop-index-if-present	keycloak	META-INF/jpa-changelog-24.0.2.xml	2027-01-02 09:38:37.639939	124	MARK_RAN	9:04baaf56c116ed19951cbc2cca584022	dropIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
24.0.2-27967-reindex	keycloak	META-INF/jpa-changelog-24.0.2.xml	2027-01-02 09:38:37.641149	125	MARK_RAN	9:d3d977031d431db16e2c181ce49d73e9	createIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.25.1	\N	\N	8882716848
25.0.0-28265-tables	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.643989	126	EXECUTED	9:deda2df035df23388af95bbd36c17cef	addColumn tableName=OFFLINE_USER_SESSION; addColumn tableName=OFFLINE_CLIENT_SESSION		\N	4.25.1	\N	\N	8882716848
25.0.0-28265-index-creation	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.646442	127	EXECUTED	9:3e96709818458ae49f3c679ae58d263a	createIndex indexName=IDX_OFFLINE_USS_BY_LAST_SESSION_REFRESH, tableName=OFFLINE_USER_SESSION		\N	4.25.1	\N	\N	8882716848
25.0.0-28265-index-cleanup	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.649358	128	EXECUTED	9:8c0cfa341a0474385b324f5c4b2dfcc1	dropIndex indexName=IDX_OFFLINE_USS_CREATEDON, tableName=OFFLINE_USER_SESSION; dropIndex indexName=IDX_OFFLINE_USS_PRELOAD, tableName=OFFLINE_USER_SESSION; dropIndex indexName=IDX_OFFLINE_USS_BY_USERSESS, tableName=OFFLINE_USER_SESSION; dropIndex ...		\N	4.25.1	\N	\N	8882716848
25.0.0-28265-index-2-mysql	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.650596	129	MARK_RAN	9:b7ef76036d3126bb83c2423bf4d449d6	createIndex indexName=IDX_OFFLINE_USS_BY_BROKER_SESSION_ID, tableName=OFFLINE_USER_SESSION		\N	4.25.1	\N	\N	8882716848
25.0.0-28265-index-2-not-mysql	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.653108	130	EXECUTED	9:23396cf51ab8bc1ae6f0cac7f9f6fcf7	createIndex indexName=IDX_OFFLINE_USS_BY_BROKER_SESSION_ID, tableName=OFFLINE_USER_SESSION		\N	4.25.1	\N	\N	8882716848
25.0.0-org	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.657065	131	EXECUTED	9:5c859965c2c9b9c72136c360649af157	createTable tableName=ORG; addUniqueConstraint constraintName=UK_ORG_NAME, tableName=ORG; addUniqueConstraint constraintName=UK_ORG_GROUP, tableName=ORG; createTable tableName=ORG_DOMAIN		\N	4.25.1	\N	\N	8882716848
unique-consentuser	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.661609	132	EXECUTED	9:5857626a2ea8767e9a6c66bf3a2cb32f	customChange; dropUniqueConstraint constraintName=UK_JKUWUVD56ONTGSUHOGM8UEWRT, tableName=USER_CONSENT; addUniqueConstraint constraintName=UK_LOCAL_CONSENT, tableName=USER_CONSENT; addUniqueConstraint constraintName=UK_EXTERNAL_CONSENT, tableName=...		\N	4.25.1	\N	\N	8882716848
unique-consentuser-mysql	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.662613	133	MARK_RAN	9:b79478aad5adaa1bc428e31563f55e8e	customChange; dropUniqueConstraint constraintName=UK_JKUWUVD56ONTGSUHOGM8UEWRT, tableName=USER_CONSENT; addUniqueConstraint constraintName=UK_LOCAL_CONSENT, tableName=USER_CONSENT; addUniqueConstraint constraintName=UK_EXTERNAL_CONSENT, tableName=...		\N	4.25.1	\N	\N	8882716848
25.0.0-28861-index-creation	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:37.665103	134	EXECUTED	9:b9acb58ac958d9ada0fe12a5d4794ab1	createIndex indexName=IDX_PERM_TICKET_REQUESTER, tableName=RESOURCE_SERVER_PERM_TICKET; createIndex indexName=IDX_PERM_TICKET_OWNER, tableName=RESOURCE_SERVER_PERM_TICKET		\N	4.25.1	\N	\N	8882716848
20.0.0-12964-supported-dbs-edb-migration	keycloak	META-INF/jpa-changelog-20.0.0.xml	2027-01-02 09:38:56.078641	135	EXECUTED	9:a6b18a8e38062df5793edbe064f4aecd	dropIndex indexName=IDX_GROUP_ATT_BY_NAME_VALUE, tableName=GROUP_ATTRIBUTE; createIndex indexName=IDX_GROUP_ATT_BY_NAME_VALUE, tableName=GROUP_ATTRIBUTE		\N	4.33.0	\N	\N	8882734158
client-attributes-string-accomodation-fixed-pre-drop-index	keycloak	META-INF/jpa-changelog-20.0.0.xml	2027-01-02 09:38:56.083271	136	MARK_RAN	9:04baaf56c116ed19951cbc2cca584022	dropIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.33.0	\N	\N	8882734158
client-attributes-string-accomodation-fixed-post-create-index	keycloak	META-INF/jpa-changelog-20.0.0.xml	2027-01-02 09:38:56.086241	137	MARK_RAN	9:bd2bd0fc7768cf0845ac96a8786fa735	createIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.33.0	\N	\N	8882734158
24.0.0-26618-edb-migration	keycloak	META-INF/jpa-changelog-24.0.0.xml	2027-01-02 09:38:56.117324	138	EXECUTED	9:2f684b29d414cd47efe3a3599f390741	dropIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES; createIndex indexName=IDX_CLIENT_ATT_BY_NAME_VALUE, tableName=CLIENT_ATTRIBUTES		\N	4.33.0	\N	\N	8882734158
25.0.0-28265-index-cleanup-uss-createdon	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:56.12266	139	MARK_RAN	9:78ab4fc129ed5e8265dbcc3485fba92f	dropIndex indexName=IDX_OFFLINE_USS_CREATEDON, tableName=OFFLINE_USER_SESSION		\N	4.33.0	\N	\N	8882734158
25.0.0-28265-index-cleanup-uss-preload	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:56.127502	140	MARK_RAN	9:de5f7c1f7e10994ed8b62e621d20eaab	dropIndex indexName=IDX_OFFLINE_USS_PRELOAD, tableName=OFFLINE_USER_SESSION		\N	4.33.0	\N	\N	8882734158
25.0.0-28265-index-cleanup-uss-by-usersess	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:56.132182	141	MARK_RAN	9:6eee220d024e38e89c799417ec33667f	dropIndex indexName=IDX_OFFLINE_USS_BY_USERSESS, tableName=OFFLINE_USER_SESSION		\N	4.33.0	\N	\N	8882734158
25.0.0-28265-index-cleanup-css-preload	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:56.139923	142	MARK_RAN	9:5411d2fb2891d3e8d63ddb55dfa3c0c9	dropIndex indexName=IDX_OFFLINE_CSS_PRELOAD, tableName=OFFLINE_CLIENT_SESSION		\N	4.33.0	\N	\N	8882734158
unique-consentuser-edb-migration	keycloak	META-INF/jpa-changelog-25.0.0.xml	2027-01-02 09:38:56.145697	143	MARK_RAN	9:5857626a2ea8767e9a6c66bf3a2cb32f	customChange; dropUniqueConstraint constraintName=UK_JKUWUVD56ONTGSUHOGM8UEWRT, tableName=USER_CONSENT; addUniqueConstraint constraintName=UK_LOCAL_CONSENT, tableName=USER_CONSENT; addUniqueConstraint constraintName=UK_EXTERNAL_CONSENT, tableName=...		\N	4.33.0	\N	\N	8882734158
26.0.0-org-alias	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.154646	144	EXECUTED	9:6ef7d63e4412b3c2d66ed179159886a4	addColumn tableName=ORG; update tableName=ORG; addNotNullConstraint columnName=ALIAS, tableName=ORG; addUniqueConstraint constraintName=UK_ORG_ALIAS, tableName=ORG		\N	4.33.0	\N	\N	8882734158
26.0.0-org-group	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.168756	145	EXECUTED	9:da8e8087d80ef2ace4f89d8c5b9ca223	addColumn tableName=KEYCLOAK_GROUP; update tableName=KEYCLOAK_GROUP; addNotNullConstraint columnName=TYPE, tableName=KEYCLOAK_GROUP; customChange		\N	4.33.0	\N	\N	8882734158
26.0.0-org-indexes	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.187478	146	EXECUTED	9:79b05dcd610a8c7f25ec05135eec0857	createIndex indexName=IDX_ORG_DOMAIN_ORG_ID, tableName=ORG_DOMAIN		\N	4.33.0	\N	\N	8882734158
26.0.0-org-group-membership	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.192629	147	EXECUTED	9:a6ace2ce583a421d89b01ba2a28dc2d4	addColumn tableName=USER_GROUP_MEMBERSHIP; update tableName=USER_GROUP_MEMBERSHIP; addNotNullConstraint columnName=MEMBERSHIP_TYPE, tableName=USER_GROUP_MEMBERSHIP		\N	4.33.0	\N	\N	8882734158
31296-persist-revoked-access-tokens	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.196997	148	EXECUTED	9:64ef94489d42a358e8304b0e245f0ed4	createTable tableName=REVOKED_TOKEN; addPrimaryKey constraintName=CONSTRAINT_RT, tableName=REVOKED_TOKEN		\N	4.33.0	\N	\N	8882734158
31725-index-persist-revoked-access-tokens	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.215998	149	EXECUTED	9:b994246ec2bf7c94da881e1d28782c7b	createIndex indexName=IDX_REV_TOKEN_ON_EXPIRE, tableName=REVOKED_TOKEN		\N	4.33.0	\N	\N	8882734158
26.0.0-idps-for-login	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.251296	150	EXECUTED	9:51f5fffadf986983d4bd59582c6c1604	addColumn tableName=IDENTITY_PROVIDER; createIndex indexName=IDX_IDP_REALM_ORG, tableName=IDENTITY_PROVIDER; createIndex indexName=IDX_IDP_FOR_LOGIN, tableName=IDENTITY_PROVIDER; customChange		\N	4.33.0	\N	\N	8882734158
26.0.0-32583-drop-redundant-index-on-client-session	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.257424	151	EXECUTED	9:24972d83bf27317a055d234187bb4af9	dropIndex indexName=IDX_US_SESS_ID_ON_CL_SESS, tableName=OFFLINE_CLIENT_SESSION		\N	4.33.0	\N	\N	8882734158
26.0.0.32582-remove-tables-user-session-user-session-note-and-client-session	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.268638	152	EXECUTED	9:febdc0f47f2ed241c59e60f58c3ceea5	dropTable tableName=CLIENT_SESSION_ROLE; dropTable tableName=CLIENT_SESSION_NOTE; dropTable tableName=CLIENT_SESSION_PROT_MAPPER; dropTable tableName=CLIENT_SESSION_AUTH_STATUS; dropTable tableName=CLIENT_USER_SESSION_NOTE; dropTable tableName=CLI...		\N	4.33.0	\N	\N	8882734158
26.0.0-33201-org-redirect-url	keycloak	META-INF/jpa-changelog-26.0.0.xml	2027-01-02 09:38:56.273596	153	EXECUTED	9:4d0e22b0ac68ebe9794fa9cb752ea660	addColumn tableName=ORG		\N	4.33.0	\N	\N	8882734158
29399-jdbc-ping-default	keycloak	META-INF/jpa-changelog-26.1.0.xml	2027-01-02 09:38:56.279531	154	EXECUTED	9:007dbe99d7203fca403b89d4edfdf21e	createTable tableName=JGROUPS_PING; addPrimaryKey constraintName=CONSTRAINT_JGROUPS_PING, tableName=JGROUPS_PING		\N	4.33.0	\N	\N	8882734158
26.1.0-34013	keycloak	META-INF/jpa-changelog-26.1.0.xml	2027-01-02 09:38:56.285602	155	EXECUTED	9:e6b686a15759aef99a6d758a5c4c6a26	addColumn tableName=ADMIN_EVENT_ENTITY		\N	4.33.0	\N	\N	8882734158
26.1.0-34380	keycloak	META-INF/jpa-changelog-26.1.0.xml	2027-01-02 09:38:56.290554	156	EXECUTED	9:ac8b9edb7c2b6c17a1c7a11fcf5ccf01	dropTable tableName=USERNAME_LOGIN_FAILURE		\N	4.33.0	\N	\N	8882734158
26.2.0-36750	keycloak	META-INF/jpa-changelog-26.2.0.xml	2027-01-02 09:38:56.296161	157	EXECUTED	9:b49ce951c22f7eb16480ff085640a33a	createTable tableName=SERVER_CONFIG		\N	4.33.0	\N	\N	8882734158
26.2.0-26106	keycloak	META-INF/jpa-changelog-26.2.0.xml	2027-01-02 09:38:56.30009	158	EXECUTED	9:b5877d5dab7d10ff3a9d209d7beb6680	addColumn tableName=CREDENTIAL		\N	4.33.0	\N	\N	8882734158
26.2.6-39866-duplicate	keycloak	META-INF/jpa-changelog-26.2.6.xml	2027-01-02 09:38:56.304872	159	EXECUTED	9:1dc67ccee24f30331db2cba4f372e40e	customChange		\N	4.33.0	\N	\N	8882734158
26.2.6-39866-uk	keycloak	META-INF/jpa-changelog-26.2.6.xml	2027-01-02 09:38:56.309927	160	EXECUTED	9:b70b76f47210cf0a5f4ef0e219eac7cd	addUniqueConstraint constraintName=UK_MIGRATION_VERSION, tableName=MIGRATION_MODEL		\N	4.33.0	\N	\N	8882734158
26.2.6-40088-duplicate	keycloak	META-INF/jpa-changelog-26.2.6.xml	2027-01-02 09:38:56.314123	161	EXECUTED	9:cc7e02ed69ab31979afb1982f9670e8f	customChange		\N	4.33.0	\N	\N	8882734158
26.2.6-40088-uk	keycloak	META-INF/jpa-changelog-26.2.6.xml	2027-01-02 09:38:56.319949	162	EXECUTED	9:5bb848128da7bc4595cc507383325241	addUniqueConstraint constraintName=UK_MIGRATION_UPDATE_TIME, tableName=MIGRATION_MODEL		\N	4.33.0	\N	\N	8882734158
26.3.0-groups-description	keycloak	META-INF/jpa-changelog-26.3.0.xml	2027-01-02 09:38:56.324655	163	EXECUTED	9:e1a3c05574326fb5b246b73b9a4c4d49	addColumn tableName=KEYCLOAK_GROUP		\N	4.33.0	\N	\N	8882734158
26.4.0-40933-saml-encryption-attributes	keycloak	META-INF/jpa-changelog-26.4.0.xml	2027-01-02 09:38:56.332066	164	EXECUTED	9:7e9eaba362ca105efdda202303a4fe49	customChange		\N	4.33.0	\N	\N	8882734158
26.4.0-51321	keycloak	META-INF/jpa-changelog-26.4.0.xml	2027-01-02 09:38:56.357045	165	EXECUTED	9:34bab2bc56f75ffd7e347c580874e306	createIndex indexName=IDX_EVENT_ENTITY_USER_ID_TYPE, tableName=EVENT_ENTITY		\N	4.33.0	\N	\N	8882734158
40343-workflow-state-table	keycloak	META-INF/jpa-changelog-26.4.0.xml	2027-01-02 09:38:56.400648	166	EXECUTED	9:ed3ab4723ceed210e5b5e60ac4562106	createTable tableName=WORKFLOW_STATE; addPrimaryKey constraintName=PK_WORKFLOW_STATE, tableName=WORKFLOW_STATE; addUniqueConstraint constraintName=UQ_WORKFLOW_RESOURCE, tableName=WORKFLOW_STATE; createIndex indexName=IDX_WORKFLOW_STATE_STEP, table...		\N	4.33.0	\N	\N	8882734158
26.5.0-index-offline-css-by-client	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.43219	167	EXECUTED	9:383e981ce95d16e32af757b7998820f7	createIndex indexName=IDX_OFFLINE_CSS_BY_CLIENT, tableName=OFFLINE_CLIENT_SESSION		\N	4.33.0	\N	\N	8882734158
26.5.0-index-offline-css-by-client-storage-provider	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.450775	168	EXECUTED	9:f5bc200e6fa7d7e483854dee535ca425	createIndex indexName=IDX_OFFLINE_CSS_BY_CLIENT_STORAGE_PROVIDER, tableName=OFFLINE_CLIENT_SESSION		\N	4.33.0	\N	\N	8882734158
26.5.0-idp-config-allow-null-fixed-drop-mssql-index	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.453128	169	MARK_RAN	9:50c51d2c98cd1d624eb1c485c3cf1f75	dropIndex indexName=IDX_IDP_FOR_LOGIN, tableName=IDENTITY_PROVIDER		\N	4.33.0	\N	\N	8882734158
26.5.0-idp-config-allow-null	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.46055	170	EXECUTED	9:b667fb087874303b324c1af7fae4f606	dropDefaultValue columnName=TRUST_EMAIL, tableName=IDENTITY_PROVIDER; dropNotNullConstraint columnName=TRUST_EMAIL, tableName=IDENTITY_PROVIDER; dropNotNullConstraint columnName=STORE_TOKEN, tableName=IDENTITY_PROVIDER; dropDefaultValue columnName...		\N	4.33.0	\N	\N	8882734158
26.5.0-idp-config-allow-null-fixed-create-mssql-index	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.462715	171	MARK_RAN	9:dcbbb24c151c3b0b59f12fede23cc94d	createIndex indexName=IDX_IDP_FOR_LOGIN, tableName=IDENTITY_PROVIDER		\N	4.33.0	\N	\N	8882734158
26.5.0-remove-workflow-provider-id-column	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.480372	172	EXECUTED	9:d8eeb324484d45e946d03b953e168b21	dropIndex indexName=IDX_WORKFLOW_STATE_PROVIDER, tableName=WORKFLOW_STATE; createIndex indexName=IDX_WORKFLOW_STATE_PROVIDER, tableName=WORKFLOW_STATE; dropColumn columnName=WORKFLOW_PROVIDER_ID, tableName=WORKFLOW_STATE		\N	4.33.0	\N	\N	8882734158
26.5.0-add-remember-me	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.486003	173	EXECUTED	9:a7273ea8b21bd2f674c9c49141999f05	addColumn tableName=OFFLINE_USER_SESSION		\N	4.33.0	\N	\N	8882734158
26.5.0-add-sess-refresh-idx	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.504317	174	EXECUTED	9:ce49383d317ccbcd3434d1f21172b0b7	createIndex indexName=IDX_USER_SESSION_EXPIRATION_CREATED, tableName=OFFLINE_USER_SESSION		\N	4.33.0	\N	\N	8882734158
26.5.0-add-sess-create-idx	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.522353	175	EXECUTED	9:aaee09e23a4d8468fbc5c51b7b314c58	createIndex indexName=IDX_USER_SESSION_EXPIRATION_LAST_REFRESH, tableName=OFFLINE_USER_SESSION		\N	4.33.0	\N	\N	8882734158
26.5.0-drop-sess-refresh-idx	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.529378	176	EXECUTED	9:f0082210b6ccbbaf81287c27aa23753c	dropIndex indexName=IDX_OFFLINE_USS_BY_LAST_SESSION_REFRESH, tableName=OFFLINE_USER_SESSION		\N	4.33.0	\N	\N	8882734158
26.5.0-mysql-mariadb-default-charset-collation	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.531085	177	MARK_RAN	9:1b383fa60d2db0a8952b365e725f9d16	customChange		\N	4.33.0	\N	\N	8882734158
26.5.0-invitations-table-fixed2	keycloak	META-INF/jpa-changelog-26.5.0.xml	2027-01-02 09:38:56.574157	178	EXECUTED	9:322cb11fc03181903dcd67a54f8b3cf0	createTable tableName=ORG_INVITATION; addForeignKeyConstraint baseTableName=ORG_INVITATION, constraintName=FK_ORG_INVITATION_ORG, referencedTableName=ORG; createIndex indexName=IDX_ORG_INVITATION_ORG_ID, tableName=ORG_INVITATION; createIndex index...		\N	4.33.0	\N	\N	8882734158
26.6.0-45009-broker-link-user-id	keycloak	META-INF/jpa-changelog-26.6.0.xml	2027-01-02 09:38:56.591414	179	EXECUTED	9:05026bbbc8d2ead5afcbda2f5fdf3a2b	createIndex indexName=IDX_BROKER_LINK_USER_ID, tableName=BROKER_LINK		\N	4.33.0	\N	\N	8882734158
26.6.0-45009-broker-link-identity-provider	keycloak	META-INF/jpa-changelog-26.6.0.xml	2027-01-02 09:38:56.608102	180	EXECUTED	9:7d9a0253c9de7be754efef8bba4265bd	createIndex indexName=IDX_BROKER_LINK_IDENTITY_PROVIDER, tableName=BROKER_LINK		\N	4.33.0	\N	\N	8882734158
\.


--
-- Data for Name: databasechangelog_radius_dm; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.databasechangelog_radius_dm (id, author, filename, dateexecuted, orderexecuted, exectype, md5sum, description, comments, tag, liquibase, contexts, labels, deployment_id) FROM stdin;
dm-1.0.1	vaszakharchenko@gmail.com	dm-changelog.xml	2027-01-02 09:38:37.687511	1	EXECUTED	9:5feeb7df97fd38c64aae0f3ad85e9e3b	createTable tableName=RADIUS_DM_SESSION; addPrimaryKey constraintName=PK_RADIUS_DM_SESSION, tableName=RADIUS_DM_SESSION; addForeignKeyConstraint baseTableName=RADIUS_DM_SESSION, constraintName=fk_dm_session_realm, referencedTableName=REALM; addFor...		\N	4.25.1	\N	\N	8882717680
dm-1.0.1_2	vaszakharchenko@gmail.com	dm-changelog.xml	2027-01-02 09:38:37.690121	2	EXECUTED	9:05fe9fbc607177a2766458244638ba66	dropNotNullConstraint columnName=END_DATE, tableName=RADIUS_DM_SESSION		\N	4.25.1	\N	\N	8882717680
dm-1.0.1_3	vaszakharchenko@gmail.com	dm-changelog.xml	2027-01-02 09:38:37.694164	3	EXECUTED	9:4d71e048dc969bf2c783597a17662b2b	addColumn tableName=RADIUS_DM_SESSION		\N	4.25.1	\N	\N	8882717680
dm-1.0.1_4	vaszakharchenko@gmail.com	dm-changelog.xml	2027-01-02 09:38:37.696698	4	EXECUTED	9:ae32a0e62c88c5f4cbdbd38e5220d385	addColumn tableName=RADIUS_DM_SESSION		\N	4.25.1	\N	\N	8882717680
dm-1.0.1_5	vaszakharchenko@gmail.com	dm-changelog.xml	2027-01-02 09:38:37.698696	5	EXECUTED	9:74c10b0c998d6ce90cac46c6d6d4b095	addColumn tableName=RADIUS_DM_SESSION		\N	4.25.1	\N	\N	8882717680
dm-1.0.1_6	vaszakharchenko@gmail.com	dm-changelog.xml	2027-01-02 09:38:37.703755	6	EXECUTED	9:0acb0b2e00aef2926fb84476d7dfc64b	dropColumn columnName=END_CAUSE, tableName=RADIUS_DM_SESSION; dropColumn columnName=END_STATUS, tableName=RADIUS_DM_SESSION; dropColumn columnName=END_MESSAGE, tableName=RADIUS_DM_SESSION; dropColumn columnName=END_ATTEMPTS, tableName=RADIUS_DM_SE...		\N	4.25.1	\N	\N	8882717680
dm-1.0.1_7	vaszakharchenko@gmail.com	dm-changelog.xml	2027-01-02 09:38:37.706093	7	EXECUTED	9:7bf2f918c2850c28f19e8302e8ea8f67	dropNotNullConstraint columnName=END_DATE, tableName=RADIUS_DM_KEYCLOAK_END_SESSION		\N	4.25.1	\N	\N	8882717680
dm-1.3.3	vaszakharchenko@gmail.com	dm-changelog.xml	2027-01-02 09:38:37.709306	8	EXECUTED	9:3649006eab703ed87bf57bd62d90082e	addColumn tableName=RADIUS_DM_SESSION		\N	4.25.1	\N	\N	8882717680
\.


--
-- Data for Name: databasechangeloglock; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.databasechangeloglock (id, locked, lockgranted, lockedby) FROM stdin;
1	f	\N	\N
1000	f	\N	\N
\.


--
-- Data for Name: default_client_scope; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.default_client_scope (realm_id, scope_id, default_scope) FROM stdin;
6e7005ce-2363-46d3-a3c3-308d1f95af41	d545e464-64d6-4401-b088-ab57552be4ab	f
6e7005ce-2363-46d3-a3c3-308d1f95af41	5def84dc-99ff-4031-8359-8a58f2997101	t
6e7005ce-2363-46d3-a3c3-308d1f95af41	50e70fa9-2a0b-4fd8-b82b-99ccc1156683	t
6e7005ce-2363-46d3-a3c3-308d1f95af41	3e610e2f-d455-48d1-b91f-12147fdb33cf	t
6e7005ce-2363-46d3-a3c3-308d1f95af41	36bd5187-f39b-4241-9cf5-40d387e8f322	f
6e7005ce-2363-46d3-a3c3-308d1f95af41	5f27eb5f-6456-4b9c-b450-759a1bc7e879	f
6e7005ce-2363-46d3-a3c3-308d1f95af41	dd9164e6-52df-4391-89f2-a82ddc8c4b6f	t
6e7005ce-2363-46d3-a3c3-308d1f95af41	aa7e95db-b721-40a2-a74b-1e8e3bb097e5	t
6e7005ce-2363-46d3-a3c3-308d1f95af41	a867207d-79a9-42d3-b9fa-19f1063a1618	f
6e7005ce-2363-46d3-a3c3-308d1f95af41	fe8a018f-2e48-4fdf-b912-235b25c2d455	t
6e7005ce-2363-46d3-a3c3-308d1f95af41	4f01781c-eef3-43b0-9bb2-26711ea38ed0	t
Radius-Realm-example	40e46c02-05b6-43d1-a704-62bd74214179	t
Radius-Realm-example	46a9e16f-5cc9-43af-a96a-17e80e981b27	t
Radius-Realm-example	b09914c2-7e7e-4ad2-bf90-ce2f73b25012	t
Radius-Realm-example	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566	t
Radius-Realm-example	ed0b4785-bfb0-4535-9db0-281a16e17d34	t
Radius-Realm-example	70878332-9b2d-44e7-89f8-09ce56a498c8	f
Radius-Realm-example	9263b59e-5cb4-4523-800e-3d129dfad9a4	f
Radius-Realm-example	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb	f
Radius-Realm-example	e66ebaad-421d-4566-9e3c-862917b957e6	f
Radius-Realm-example	5203de48-2dd0-4b68-ab45-c4a9c02b8fc3	t
Radius-Realm-example	647b5ec8-bf56-4dca-8646-c45206953ae5	t
\.


--
-- Data for Name: event_entity; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.event_entity (id, client_id, details_json, error, ip_address, realm_id, session_id, event_time, type, user_id, details_json_long_value) FROM stdin;
\.


--
-- Data for Name: fed_user_attribute; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.fed_user_attribute (id, name, user_id, realm_id, storage_provider_id, value, long_value_hash, long_value_hash_lower_case, long_value) FROM stdin;
\.


--
-- Data for Name: fed_user_consent; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.fed_user_consent (id, client_id, user_id, realm_id, storage_provider_id, created_date, last_updated_date, client_storage_provider, external_client_id) FROM stdin;
\.


--
-- Data for Name: fed_user_consent_cl_scope; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.fed_user_consent_cl_scope (user_consent_id, scope_id) FROM stdin;
\.


--
-- Data for Name: fed_user_credential; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.fed_user_credential (id, salt, type, created_date, user_id, realm_id, storage_provider_id, user_label, secret_data, credential_data, priority) FROM stdin;
\.


--
-- Data for Name: fed_user_group_membership; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.fed_user_group_membership (group_id, user_id, realm_id, storage_provider_id) FROM stdin;
\.


--
-- Data for Name: fed_user_required_action; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.fed_user_required_action (required_action, user_id, realm_id, storage_provider_id) FROM stdin;
\.


--
-- Data for Name: fed_user_role_mapping; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.fed_user_role_mapping (role_id, user_id, realm_id, storage_provider_id) FROM stdin;
\.


--
-- Data for Name: federated_identity; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.federated_identity (identity_provider, realm_id, federated_user_id, federated_username, token, user_id) FROM stdin;
\.


--
-- Data for Name: federated_user; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.federated_user (id, storage_provider_id, realm_id) FROM stdin;
\.


--
-- Data for Name: group_attribute; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.group_attribute (id, name, value, group_id) FROM stdin;
\.


--
-- Data for Name: group_role_mapping; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.group_role_mapping (role_id, group_id) FROM stdin;
\.


--
-- Data for Name: identity_provider; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.identity_provider (internal_id, enabled, provider_alias, provider_id, store_token, authenticate_by_default, realm_id, add_token_role, trust_email, first_broker_login_flow_id, post_broker_login_flow_id, provider_display_name, link_only, organization_id, hide_on_login) FROM stdin;
\.


--
-- Data for Name: identity_provider_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.identity_provider_config (identity_provider_id, value, name) FROM stdin;
\.


--
-- Data for Name: identity_provider_mapper; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.identity_provider_mapper (id, name, idp_alias, idp_mapper_name, realm_id) FROM stdin;
\.


--
-- Data for Name: idp_mapper_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.idp_mapper_config (idp_mapper_id, value, name) FROM stdin;
\.


--
-- Data for Name: jgroups_ping; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.jgroups_ping (address, name, cluster_name, ip, coord) FROM stdin;
\.


--
-- Data for Name: keycloak_group; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.keycloak_group (id, name, parent_group, realm_id, type, description) FROM stdin;
\.


--
-- Data for Name: keycloak_role; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.keycloak_role (id, client_realm_constraint, client_role, description, name, realm_id, client, realm) FROM stdin;
87927e82-67dd-487a-bff8-f0bdc6354128	6e7005ce-2363-46d3-a3c3-308d1f95af41	f	${role_default-roles}	default-roles-master	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N	\N
5b79b1bb-3f4b-491f-93e9-292199f1cc56	6e7005ce-2363-46d3-a3c3-308d1f95af41	f	${role_admin}	admin	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N	\N
75c4eef9-afba-4621-a53b-78ad7c822b9b	6e7005ce-2363-46d3-a3c3-308d1f95af41	f	${role_create-realm}	create-realm	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N	\N
c7dc8e47-415d-40ae-b5ad-b309692135aa	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_create-client}	create-client	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
95e11544-aec7-4f01-84ae-f31647c0ba4f	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_view-realm}	view-realm	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
5124b90a-644c-4e66-ad93-9443ed57ca82	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_view-users}	view-users	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
840f25d3-96ba-4baf-9964-cfe6c4c33bd9	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_view-clients}	view-clients	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
8f9a338b-7a2f-474b-bc64-4cc5c4a04228	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_view-events}	view-events	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
59833da9-9298-474f-a7dc-5c431d24bde1	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_view-identity-providers}	view-identity-providers	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
1a0a6afa-cf38-4805-8dfd-c756f5888e0d	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_view-authorization}	view-authorization	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
c5a50d51-f3d9-430d-abda-766cefaa5048	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_manage-realm}	manage-realm	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
0177f3a6-e6eb-49f5-9e13-69307b760141	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_manage-users}	manage-users	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
ca34bf38-2828-4769-89eb-8aac384354e5	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_manage-clients}	manage-clients	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
319dd2ef-49d4-4737-bb64-a2ab76efcf21	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_manage-events}	manage-events	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
f8d760ad-6625-4a11-84c4-b5ae340ae892	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_manage-identity-providers}	manage-identity-providers	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
284ff9bb-53bd-42bc-aaac-97c4943b1250	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_manage-authorization}	manage-authorization	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
387fa231-5936-4e4a-9ba0-512c40d8068f	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_query-users}	query-users	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
ade3de28-d34c-4bb8-b1ba-f35709a0b2b7	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_query-clients}	query-clients	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
48a00ea7-3a2e-4ea5-bf80-77b1316259e3	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_query-realms}	query-realms	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
2d2248ae-a2c1-4933-a560-3e0de4c29093	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_query-groups}	query-groups	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
c2aebb4e-fc3a-4328-b892-39de376d6eda	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	${role_view-profile}	view-profile	6e7005ce-2363-46d3-a3c3-308d1f95af41	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	\N
b17caa4e-7aaa-4e3a-a202-54ece4514bb8	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	${role_manage-account}	manage-account	6e7005ce-2363-46d3-a3c3-308d1f95af41	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	\N
4613cc8e-15f9-48c9-ad0f-0633f23e4d1a	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	${role_manage-account-links}	manage-account-links	6e7005ce-2363-46d3-a3c3-308d1f95af41	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	\N
e829bd86-e2f3-4345-9a98-43a4fe5a4340	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	${role_view-applications}	view-applications	6e7005ce-2363-46d3-a3c3-308d1f95af41	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	\N
acb3060d-133e-4bf5-98d9-9a385c253962	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	${role_view-consent}	view-consent	6e7005ce-2363-46d3-a3c3-308d1f95af41	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	\N
14ac02c5-4b06-49ca-ad6e-cb7c342275a8	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	${role_manage-consent}	manage-consent	6e7005ce-2363-46d3-a3c3-308d1f95af41	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	\N
438a381f-1f71-41d2-a335-7428393362d3	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	${role_view-groups}	view-groups	6e7005ce-2363-46d3-a3c3-308d1f95af41	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	\N
3f66e7e0-981b-4336-b08e-c15ee18d51d1	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	t	${role_delete-account}	delete-account	6e7005ce-2363-46d3-a3c3-308d1f95af41	0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	\N
37e38cbc-41ae-4ad9-88ea-a1e5cc72ebb5	7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	t	${role_read-token}	read-token	6e7005ce-2363-46d3-a3c3-308d1f95af41	7cb80a6d-5f83-4d5c-a30e-4ecf408e7cf0	\N
efcf94ae-4fca-42c9-9182-8310d3a309e7	41ce13ab-ff09-40f9-a3df-ebbfca866235	t	${role_impersonation}	impersonation	6e7005ce-2363-46d3-a3c3-308d1f95af41	41ce13ab-ff09-40f9-a3df-ebbfca866235	\N
3088c0b5-3333-4644-ab53-8a9dc2f14bca	6e7005ce-2363-46d3-a3c3-308d1f95af41	f	${role_offline-access}	offline_access	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N	\N
a5a8b263-acb1-416c-ac9a-6a4d415ea0c0	6e7005ce-2363-46d3-a3c3-308d1f95af41	f	${role_uma_authorization}	uma_authorization	6e7005ce-2363-46d3-a3c3-308d1f95af41	\N	\N
121d0294-a0fa-454b-a11b-88de19bc6d48	Radius-Realm-example	f	${role_default-roles}	default-roles-radius-realm-example	Radius-Realm-example	\N	\N
9852f179-a7cf-4e78-b02d-ab2b2c69888f	00a239e2-8856-449c-a1af-70f41028473f	t	${role_create-client}	create-client	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
9a9ac3c1-1d03-442b-8742-bd551cb1924c	00a239e2-8856-449c-a1af-70f41028473f	t	${role_view-realm}	view-realm	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
b605146c-7472-4c81-ba67-cdb481347c7d	00a239e2-8856-449c-a1af-70f41028473f	t	${role_view-users}	view-users	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
e2d30a47-e26b-4714-a8af-f01a013a0303	00a239e2-8856-449c-a1af-70f41028473f	t	${role_view-clients}	view-clients	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
2817ef7b-b07a-4648-9826-60fa50929553	00a239e2-8856-449c-a1af-70f41028473f	t	${role_view-events}	view-events	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
41cbe824-f147-468a-a962-e516369f4270	00a239e2-8856-449c-a1af-70f41028473f	t	${role_view-identity-providers}	view-identity-providers	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
df5c9b9c-d7ac-47a2-944f-7829b9b60f49	00a239e2-8856-449c-a1af-70f41028473f	t	${role_view-authorization}	view-authorization	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
943c4246-c440-4867-9d4a-a43ccf1812b3	00a239e2-8856-449c-a1af-70f41028473f	t	${role_manage-realm}	manage-realm	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
ed0af291-fa99-4c83-baac-986d699055d6	00a239e2-8856-449c-a1af-70f41028473f	t	${role_manage-users}	manage-users	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
018e714b-1390-4d4b-972d-7ce8d17e413d	00a239e2-8856-449c-a1af-70f41028473f	t	${role_manage-clients}	manage-clients	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
07a128ea-9157-4bb3-84aa-2d9ce2374906	00a239e2-8856-449c-a1af-70f41028473f	t	${role_manage-events}	manage-events	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
2bc5e644-6255-488c-b39c-e04ce96ae372	00a239e2-8856-449c-a1af-70f41028473f	t	${role_manage-identity-providers}	manage-identity-providers	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
bc6a4692-a140-415a-858c-cbc3f3f17780	00a239e2-8856-449c-a1af-70f41028473f	t	${role_manage-authorization}	manage-authorization	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
ce0d6f86-0423-4d6c-98c4-ccb010a77f58	00a239e2-8856-449c-a1af-70f41028473f	t	${role_query-users}	query-users	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
8c2ed904-e046-4563-a055-0903ce23dd8b	00a239e2-8856-449c-a1af-70f41028473f	t	${role_query-clients}	query-clients	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
5962f2bd-8fe0-4cde-ac55-89dc83366250	00a239e2-8856-449c-a1af-70f41028473f	t	${role_query-realms}	query-realms	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
c26f24ba-491b-421c-afcf-05572fe18c40	00a239e2-8856-449c-a1af-70f41028473f	t	${role_query-groups}	query-groups	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
8231f17f-5226-4e3e-b30c-102c3a4d81cb	Radius-Realm-example	f	\N	Radius Session Role	Radius-Realm-example	\N	\N
a7f44d78-f3f4-446b-acc3-fdf0fabd5d19	Radius-Realm-example	f	${role_offline-access}	offline_access	Radius-Realm-example	\N	\N
6f8976a0-3d4f-4ac6-9731-cab11f96b5e8	Radius-Realm-example	f	${role_uma_authorization}	uma_authorization	Radius-Realm-example	\N	\N
638a812d-9ce1-4dfe-ba89-020c9cfe6ab0	Radius-Realm-example	f	\N	ACCEPT_ROLE	Radius-Realm-example	\N	\N
d4c3bda9-3dec-4891-b5bf-ac0ab7feba57	Radius-Realm-example	f	\N	REJECT_ROLE	Radius-Realm-example	\N	\N
3ed867b7-6c02-478b-b95c-24535f55ae53	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_manage-clients}	manage-clients	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
94cc2f4e-fccd-49be-a908-8584f90050db	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_query-clients}	query-clients	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
7766c687-4d29-46c1-a83f-1986cfeaa5d7	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_query-groups}	query-groups	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
baa827b7-3176-4a93-881f-5a15716ed3f0	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_manage-users}	manage-users	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
6b1b5538-9698-4081-ad7c-05435ec94640	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_view-users}	view-users	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
401c9e7a-dc4e-4ebb-acf6-9621b2b578b5	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_manage-realm}	manage-realm	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
77ca153c-bd65-4817-b7ee-5cd27750cd4d	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_manage-authorization}	manage-authorization	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
1b13c918-307b-4206-9cc7-126666189c52	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_query-users}	query-users	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
69a4a269-f777-4852-b8ae-fea057ebebd7	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_manage-events}	manage-events	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
40de4ddc-db02-4c08-97d4-2ee3eea2ee62	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_manage-identity-providers}	manage-identity-providers	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
8d521826-83db-4b18-b0e2-3a862fc55f03	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_impersonation}	impersonation	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
e627e97b-143c-4070-a836-73bf42c016e9	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_view-identity-providers}	view-identity-providers	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
3376c66b-a1a1-4e6a-a90a-1ff58779fc3c	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_query-realms}	query-realms	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
d9490582-219e-4591-9a46-365750312061	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_view-authorization}	view-authorization	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
610a2478-2bf5-4360-8687-0c18e6ba0c6d	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_realm-admin}	realm-admin	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
3d154557-facb-4649-9667-46217c2ae15c	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_create-client}	create-client	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
72b31450-6b88-4bb3-8648-ae90268bff6c	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_view-realm}	view-realm	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
c7e5b6d1-868f-4835-bfac-163caacfec2e	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_view-events}	view-events	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
d939e4fe-eb89-4397-a52f-a57325a18f38	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	t	${role_view-clients}	view-clients	Radius-Realm-example	63255ee7-7ee2-41aa-abf3-35ba8dbe23ac	\N
1668a488-3371-49ba-bc2d-beddb4558861	eb3d4bfd-a26d-4760-92cd-34b5d18a511e	t	${role_read-token}	read-token	Radius-Realm-example	eb3d4bfd-a26d-4760-92cd-34b5d18a511e	\N
850d5a6b-63c8-44f5-8ecc-8806aa38c241	f55c2b51-02b8-4800-96ab-ed7d2281e203	t	${role_view-applications}	view-applications	Radius-Realm-example	f55c2b51-02b8-4800-96ab-ed7d2281e203	\N
a3314d63-2c7b-4272-b0cc-4df728e8e480	f55c2b51-02b8-4800-96ab-ed7d2281e203	t	${role_manage-consent}	manage-consent	Radius-Realm-example	f55c2b51-02b8-4800-96ab-ed7d2281e203	\N
7f2aa8a7-3874-4d23-b9e9-36995b059efb	f55c2b51-02b8-4800-96ab-ed7d2281e203	t	${role_view-consent}	view-consent	Radius-Realm-example	f55c2b51-02b8-4800-96ab-ed7d2281e203	\N
1e29b8b7-b11d-4db8-935b-dcf56cee909c	f55c2b51-02b8-4800-96ab-ed7d2281e203	t	${role_manage-account-links}	manage-account-links	Radius-Realm-example	f55c2b51-02b8-4800-96ab-ed7d2281e203	\N
c8656812-c12a-46ca-ab53-781a8b114b94	f55c2b51-02b8-4800-96ab-ed7d2281e203	t	${role_manage-account}	manage-account	Radius-Realm-example	f55c2b51-02b8-4800-96ab-ed7d2281e203	\N
6e6c2163-e5ca-4047-84eb-849f2c37d1e9	f55c2b51-02b8-4800-96ab-ed7d2281e203	t	${role_view-profile}	view-profile	Radius-Realm-example	f55c2b51-02b8-4800-96ab-ed7d2281e203	\N
f31c05bf-9901-41d0-a57f-3851d6f2096e	00a239e2-8856-449c-a1af-70f41028473f	t	${role_impersonation}	impersonation	6e7005ce-2363-46d3-a3c3-308d1f95af41	00a239e2-8856-449c-a1af-70f41028473f	\N
62880489-fe52-442f-9037-52b10003d394	f55c2b51-02b8-4800-96ab-ed7d2281e203	t	${role_delete-account}	delete-account	Radius-Realm-example	f55c2b51-02b8-4800-96ab-ed7d2281e203	\N
edac04d9-fedc-4431-8f18-0c655da45b62	f55c2b51-02b8-4800-96ab-ed7d2281e203	t	${role_view-groups}	view-groups	Radius-Realm-example	f55c2b51-02b8-4800-96ab-ed7d2281e203	\N
\.


--
-- Data for Name: migration_model; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.migration_model (id, version, update_time) FROM stdin;
hxkaw	25.0.6	1798882717
lk6ts	26.5.4	1798882737
\.


--
-- Data for Name: offline_client_session; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.offline_client_session (user_session_id, client_id, offline_flag, "timestamp", data, client_storage_provider, external_client_id, version) FROM stdin;
\.


--
-- Data for Name: offline_user_session; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.offline_user_session (user_session_id, user_id, realm_id, created_on, offline_flag, data, last_session_refresh, broker_session_id, version, remember_me) FROM stdin;
\.


--
-- Data for Name: org; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.org (id, enabled, realm_id, group_id, name, description, alias, redirect_url) FROM stdin;
\.


--
-- Data for Name: org_domain; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.org_domain (id, name, verified, org_id) FROM stdin;
\.


--
-- Data for Name: org_invitation; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.org_invitation (id, organization_id, email, first_name, last_name, created_at, expires_at, invite_link) FROM stdin;
\.


--
-- Data for Name: policy_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.policy_config (policy_id, name, value) FROM stdin;
\.


--
-- Data for Name: protocol_mapper; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.protocol_mapper (id, name, protocol, protocol_mapper_name, client_id, client_scope_id) FROM stdin;
f2bf25cb-9ed6-49aa-9d88-960272b38f54	audience resolve	openid-connect	oidc-audience-resolve-mapper	bf2d233a-53d9-40eb-9cd8-6f98a39f226d	\N
cb450b35-5cdc-4967-a4c0-cbd29391c4cd	locale	openid-connect	oidc-usermodel-attribute-mapper	05f05787-361c-4835-a2d9-512f09f2fa77	\N
411babd4-3ebf-47ae-9121-df13afa320b4	role list	saml	saml-role-list-mapper	\N	5def84dc-99ff-4031-8359-8a58f2997101
2717ae6d-b056-4d06-b3ab-9697bd0f7463	full name	openid-connect	oidc-full-name-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
6c9972b0-7d93-476a-91c0-0c3a9577dcf9	family name	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
4a24bc6d-8753-44d8-9db7-608af2acd34e	given name	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
f3d501ac-1037-4a31-a791-c39b7977391e	middle name	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
757a2d5f-c2f7-4bc3-b3de-90518abffc02	nickname	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
f97cbbf3-7f77-4fe0-a16b-cdbdd0f936c1	username	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
d2423820-6e4a-4c0f-9603-8ffd9e737f92	profile	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
221a679c-e7e5-4a45-8ad7-bd8aac059186	picture	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
a6b4cc85-a2fa-48e6-a61b-dbd3350fa493	website	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
5ab1a40b-fbd2-479e-8468-62cfc5444f71	gender	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
4b185261-7224-41ef-b089-69d696449c93	birthdate	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
01d554d9-2eef-416b-ab94-9e1934e9484f	zoneinfo	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
574f5844-aa3d-453a-9e70-d54b46d7dd0b	locale	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
7cf22aeb-7cac-4c44-becb-46df1f50a2b4	updated at	openid-connect	oidc-usermodel-attribute-mapper	\N	50e70fa9-2a0b-4fd8-b82b-99ccc1156683
775ef3f4-45f9-4b41-8874-818b2a19396b	email	openid-connect	oidc-usermodel-attribute-mapper	\N	3e610e2f-d455-48d1-b91f-12147fdb33cf
8191a1af-192b-4a28-9dff-e417c99831c5	email verified	openid-connect	oidc-usermodel-property-mapper	\N	3e610e2f-d455-48d1-b91f-12147fdb33cf
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	address	openid-connect	oidc-address-mapper	\N	36bd5187-f39b-4241-9cf5-40d387e8f322
1e2d43d9-af5e-4283-af17-ca474b75e64c	phone number	openid-connect	oidc-usermodel-attribute-mapper	\N	5f27eb5f-6456-4b9c-b450-759a1bc7e879
6242d93d-306b-4c12-8787-4ee61373c691	phone number verified	openid-connect	oidc-usermodel-attribute-mapper	\N	5f27eb5f-6456-4b9c-b450-759a1bc7e879
64165025-d40b-4514-a49b-d4ddf01ebcc8	realm roles	openid-connect	oidc-usermodel-realm-role-mapper	\N	dd9164e6-52df-4391-89f2-a82ddc8c4b6f
ffd7f622-577c-4614-ab46-70bc3335e53a	client roles	openid-connect	oidc-usermodel-client-role-mapper	\N	dd9164e6-52df-4391-89f2-a82ddc8c4b6f
df8509cb-1eb5-4965-a008-3d367ca6e521	audience resolve	openid-connect	oidc-audience-resolve-mapper	\N	dd9164e6-52df-4391-89f2-a82ddc8c4b6f
d8fe4384-80ea-44bc-b46b-0dc88bb1379c	allowed web origins	openid-connect	oidc-allowed-origins-mapper	\N	aa7e95db-b721-40a2-a74b-1e8e3bb097e5
ad4304f7-6aaf-4fca-b964-2ac5910e1cec	upn	openid-connect	oidc-usermodel-attribute-mapper	\N	a867207d-79a9-42d3-b9fa-19f1063a1618
f93e4070-eb0f-496e-968a-81c8dc6eca7a	groups	openid-connect	oidc-usermodel-realm-role-mapper	\N	a867207d-79a9-42d3-b9fa-19f1063a1618
570dfd3a-96e4-41ae-9108-95ccf41bc887	acr loa level	openid-connect	oidc-acr-mapper	\N	fe8a018f-2e48-4fdf-b912-235b25c2d455
a7878d4f-4d43-4146-af51-4f57e95b5f56	auth_time	openid-connect	oidc-usersessionmodel-note-mapper	\N	4f01781c-eef3-43b0-9bb2-26711ea38ed0
50ce6ee4-3691-4ee3-b6ce-fb43dfb46009	sub	openid-connect	oidc-sub-mapper	\N	4f01781c-eef3-43b0-9bb2-26711ea38ed0
a6aeb7b8-bc37-4a60-9832-97b6a76054de	address	openid-connect	oidc-address-mapper	\N	70878332-9b2d-44e7-89f8-09ce56a498c8
bab774b3-8314-40f2-a41f-fcccd7deb674	email	openid-connect	oidc-usermodel-property-mapper	\N	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566
2d9e3356-8788-4424-84c4-a12f76293a6f	email verified	openid-connect	oidc-usermodel-property-mapper	\N	e5fffcf5-e05c-487d-baa1-f8f8e3c3e566
5fd09068-46e1-4c22-987d-623fe225b54b	upn	openid-connect	oidc-usermodel-property-mapper	\N	e66ebaad-421d-4566-9e3c-862917b957e6
796c2625-ada3-4d42-8f44-79f692bbda3c	groups	openid-connect	oidc-usermodel-realm-role-mapper	\N	e66ebaad-421d-4566-9e3c-862917b957e6
43210eb4-93c6-4d30-ac2a-e0140a76129b	phone number	openid-connect	oidc-usermodel-attribute-mapper	\N	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb
acaa2512-f9b8-4b53-bfdb-42be2f978477	phone number verified	openid-connect	oidc-usermodel-attribute-mapper	\N	bfe9f5b5-22f2-4671-b0e9-677cbfc9b9fb
a85c0dc5-dfa0-4b9b-be42-1dbd101cec0d	website	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
f869f6da-8828-45db-bbbf-78acad53d5b3	gender	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
1d96db5d-4775-48a6-bcec-d6ea10417738	nickname	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
ab6be4d5-7bcc-4ba7-aeab-9aac80610bb9	picture	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
26e9d2ec-fc49-4665-a722-629eac00df8b	username	openid-connect	oidc-usermodel-property-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
cdbfe8e2-5822-4b66-b57a-17557b629e1c	full name	openid-connect	oidc-full-name-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
e8b974b4-3a8d-47a6-995b-b30a48474432	family name	openid-connect	oidc-usermodel-property-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
2ec10be3-6e2a-46b7-b3f5-7389174551f9	zoneinfo	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
dcb1a529-3548-45a5-bdb6-6e6d48de6d8d	middle name	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
eea215b7-cb99-4399-bb0c-123cde58f5c9	birthdate	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
e30606fa-4b37-4d2e-9487-53cb52b346cb	profile	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
0ca9e683-c7fa-4b38-9c0a-4321f71784b7	updated at	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
e28fcb20-faf2-4765-af82-2dc60ea1c748	locale	openid-connect	oidc-usermodel-attribute-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
34b4c325-208e-438f-a615-e94d56d8f977	given name	openid-connect	oidc-usermodel-property-mapper	\N	40e46c02-05b6-43d1-a704-62bd74214179
518e4f0c-ab07-44f4-b28f-0f30e4ce2b52	role list	saml	saml-role-list-mapper	\N	ed0b4785-bfb0-4535-9db0-281a16e17d34
f0d3be94-b8f5-4075-82e1-731a834d4fe7	audience resolve	openid-connect	oidc-audience-resolve-mapper	\N	b09914c2-7e7e-4ad2-bf90-ce2f73b25012
fe1dd444-3eda-475f-b83b-37a12e2b4ecd	realm roles	openid-connect	oidc-usermodel-realm-role-mapper	\N	b09914c2-7e7e-4ad2-bf90-ce2f73b25012
ddfe38a1-e9f2-44db-b8ff-e58473e9a11b	client roles	openid-connect	oidc-usermodel-client-role-mapper	\N	b09914c2-7e7e-4ad2-bf90-ce2f73b25012
b7ae4180-98be-46e8-ac62-b241240fba84	allowed web origins	openid-connect	oidc-allowed-origins-mapper	\N	46a9e16f-5cc9-43af-a96a-17e80e981b27
694fb992-ef85-4968-82b7-6a5a908e962a	audience resolve	openid-connect	oidc-audience-resolve-mapper	608e9063-aaa1-48e5-881c-c571b91b7d0b	\N
6bdac142-88ae-4aee-8ca0-4d7ce4f1d691	locale	openid-connect	oidc-usermodel-attribute-mapper	044c4805-aa31-46dc-8c26-ea4f8629ca3b	\N
f44bd93d-e982-43fa-b421-0b79d9869601	acr loa level	openid-connect	oidc-acr-mapper	\N	5203de48-2dd0-4b68-ab45-c4a9c02b8fc3
2a9fd705-dfd7-4aac-b3a5-77fa126763d8	auth_time	openid-connect	oidc-usersessionmodel-note-mapper	\N	647b5ec8-bf56-4dca-8646-c45206953ae5
3382009a-cdc1-4072-be30-e7d121bca8a8	sub	openid-connect	oidc-sub-mapper	\N	647b5ec8-bf56-4dca-8646-c45206953ae5
778812a5-b4e8-4243-aace-55a8ab1093ce	Client ID	openid-connect	oidc-usersessionmodel-note-mapper	\N	1cf0cbcd-a060-4c29-98c3-69467e0f5d3f
bd585043-6eee-4590-abf6-07b559c9a643	Client Host	openid-connect	oidc-usersessionmodel-note-mapper	\N	1cf0cbcd-a060-4c29-98c3-69467e0f5d3f
a4907885-3bee-4de6-b550-890bf8089024	Client IP Address	openid-connect	oidc-usersessionmodel-note-mapper	\N	1cf0cbcd-a060-4c29-98c3-69467e0f5d3f
f8978f74-e14c-4579-b5bc-a685b3071146	Client ID	openid-connect	oidc-usersessionmodel-note-mapper	\N	3ed687ca-4695-4ddc-a56e-7beafe29096e
b15a7ef8-784d-459a-a70f-50b113d13d3a	Client Host	openid-connect	oidc-usersessionmodel-note-mapper	\N	3ed687ca-4695-4ddc-a56e-7beafe29096e
ecf1500f-a4b4-4e9b-8b3c-3136cea573d6	Client IP Address	openid-connect	oidc-usersessionmodel-note-mapper	\N	3ed687ca-4695-4ddc-a56e-7beafe29096e
\.


--
-- Data for Name: protocol_mapper_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.protocol_mapper_config (protocol_mapper_id, value, name) FROM stdin;
cb450b35-5cdc-4967-a4c0-cbd29391c4cd	true	introspection.token.claim
cb450b35-5cdc-4967-a4c0-cbd29391c4cd	true	userinfo.token.claim
cb450b35-5cdc-4967-a4c0-cbd29391c4cd	locale	user.attribute
cb450b35-5cdc-4967-a4c0-cbd29391c4cd	true	id.token.claim
cb450b35-5cdc-4967-a4c0-cbd29391c4cd	true	access.token.claim
cb450b35-5cdc-4967-a4c0-cbd29391c4cd	locale	claim.name
cb450b35-5cdc-4967-a4c0-cbd29391c4cd	String	jsonType.label
411babd4-3ebf-47ae-9121-df13afa320b4	false	single
411babd4-3ebf-47ae-9121-df13afa320b4	Basic	attribute.nameformat
411babd4-3ebf-47ae-9121-df13afa320b4	Role	attribute.name
01d554d9-2eef-416b-ab94-9e1934e9484f	true	introspection.token.claim
01d554d9-2eef-416b-ab94-9e1934e9484f	true	userinfo.token.claim
01d554d9-2eef-416b-ab94-9e1934e9484f	zoneinfo	user.attribute
01d554d9-2eef-416b-ab94-9e1934e9484f	true	id.token.claim
01d554d9-2eef-416b-ab94-9e1934e9484f	true	access.token.claim
01d554d9-2eef-416b-ab94-9e1934e9484f	zoneinfo	claim.name
01d554d9-2eef-416b-ab94-9e1934e9484f	String	jsonType.label
221a679c-e7e5-4a45-8ad7-bd8aac059186	true	introspection.token.claim
221a679c-e7e5-4a45-8ad7-bd8aac059186	true	userinfo.token.claim
221a679c-e7e5-4a45-8ad7-bd8aac059186	picture	user.attribute
221a679c-e7e5-4a45-8ad7-bd8aac059186	true	id.token.claim
221a679c-e7e5-4a45-8ad7-bd8aac059186	true	access.token.claim
221a679c-e7e5-4a45-8ad7-bd8aac059186	picture	claim.name
221a679c-e7e5-4a45-8ad7-bd8aac059186	String	jsonType.label
2717ae6d-b056-4d06-b3ab-9697bd0f7463	true	introspection.token.claim
2717ae6d-b056-4d06-b3ab-9697bd0f7463	true	userinfo.token.claim
2717ae6d-b056-4d06-b3ab-9697bd0f7463	true	id.token.claim
2717ae6d-b056-4d06-b3ab-9697bd0f7463	true	access.token.claim
4a24bc6d-8753-44d8-9db7-608af2acd34e	true	introspection.token.claim
4a24bc6d-8753-44d8-9db7-608af2acd34e	true	userinfo.token.claim
4a24bc6d-8753-44d8-9db7-608af2acd34e	firstName	user.attribute
4a24bc6d-8753-44d8-9db7-608af2acd34e	true	id.token.claim
4a24bc6d-8753-44d8-9db7-608af2acd34e	true	access.token.claim
4a24bc6d-8753-44d8-9db7-608af2acd34e	given_name	claim.name
4a24bc6d-8753-44d8-9db7-608af2acd34e	String	jsonType.label
4b185261-7224-41ef-b089-69d696449c93	true	introspection.token.claim
4b185261-7224-41ef-b089-69d696449c93	true	userinfo.token.claim
4b185261-7224-41ef-b089-69d696449c93	birthdate	user.attribute
4b185261-7224-41ef-b089-69d696449c93	true	id.token.claim
4b185261-7224-41ef-b089-69d696449c93	true	access.token.claim
4b185261-7224-41ef-b089-69d696449c93	birthdate	claim.name
4b185261-7224-41ef-b089-69d696449c93	String	jsonType.label
574f5844-aa3d-453a-9e70-d54b46d7dd0b	true	introspection.token.claim
574f5844-aa3d-453a-9e70-d54b46d7dd0b	true	userinfo.token.claim
574f5844-aa3d-453a-9e70-d54b46d7dd0b	locale	user.attribute
574f5844-aa3d-453a-9e70-d54b46d7dd0b	true	id.token.claim
574f5844-aa3d-453a-9e70-d54b46d7dd0b	true	access.token.claim
574f5844-aa3d-453a-9e70-d54b46d7dd0b	locale	claim.name
574f5844-aa3d-453a-9e70-d54b46d7dd0b	String	jsonType.label
5ab1a40b-fbd2-479e-8468-62cfc5444f71	true	introspection.token.claim
5ab1a40b-fbd2-479e-8468-62cfc5444f71	true	userinfo.token.claim
5ab1a40b-fbd2-479e-8468-62cfc5444f71	gender	user.attribute
5ab1a40b-fbd2-479e-8468-62cfc5444f71	true	id.token.claim
5ab1a40b-fbd2-479e-8468-62cfc5444f71	true	access.token.claim
5ab1a40b-fbd2-479e-8468-62cfc5444f71	gender	claim.name
5ab1a40b-fbd2-479e-8468-62cfc5444f71	String	jsonType.label
6c9972b0-7d93-476a-91c0-0c3a9577dcf9	true	introspection.token.claim
6c9972b0-7d93-476a-91c0-0c3a9577dcf9	true	userinfo.token.claim
6c9972b0-7d93-476a-91c0-0c3a9577dcf9	lastName	user.attribute
6c9972b0-7d93-476a-91c0-0c3a9577dcf9	true	id.token.claim
6c9972b0-7d93-476a-91c0-0c3a9577dcf9	true	access.token.claim
6c9972b0-7d93-476a-91c0-0c3a9577dcf9	family_name	claim.name
6c9972b0-7d93-476a-91c0-0c3a9577dcf9	String	jsonType.label
757a2d5f-c2f7-4bc3-b3de-90518abffc02	true	introspection.token.claim
757a2d5f-c2f7-4bc3-b3de-90518abffc02	true	userinfo.token.claim
757a2d5f-c2f7-4bc3-b3de-90518abffc02	nickname	user.attribute
757a2d5f-c2f7-4bc3-b3de-90518abffc02	true	id.token.claim
757a2d5f-c2f7-4bc3-b3de-90518abffc02	true	access.token.claim
757a2d5f-c2f7-4bc3-b3de-90518abffc02	nickname	claim.name
757a2d5f-c2f7-4bc3-b3de-90518abffc02	String	jsonType.label
7cf22aeb-7cac-4c44-becb-46df1f50a2b4	true	introspection.token.claim
7cf22aeb-7cac-4c44-becb-46df1f50a2b4	true	userinfo.token.claim
7cf22aeb-7cac-4c44-becb-46df1f50a2b4	updatedAt	user.attribute
7cf22aeb-7cac-4c44-becb-46df1f50a2b4	true	id.token.claim
7cf22aeb-7cac-4c44-becb-46df1f50a2b4	true	access.token.claim
7cf22aeb-7cac-4c44-becb-46df1f50a2b4	updated_at	claim.name
7cf22aeb-7cac-4c44-becb-46df1f50a2b4	long	jsonType.label
a6b4cc85-a2fa-48e6-a61b-dbd3350fa493	true	introspection.token.claim
a6b4cc85-a2fa-48e6-a61b-dbd3350fa493	true	userinfo.token.claim
a6b4cc85-a2fa-48e6-a61b-dbd3350fa493	website	user.attribute
a6b4cc85-a2fa-48e6-a61b-dbd3350fa493	true	id.token.claim
a6b4cc85-a2fa-48e6-a61b-dbd3350fa493	true	access.token.claim
a6b4cc85-a2fa-48e6-a61b-dbd3350fa493	website	claim.name
a6b4cc85-a2fa-48e6-a61b-dbd3350fa493	String	jsonType.label
d2423820-6e4a-4c0f-9603-8ffd9e737f92	true	introspection.token.claim
d2423820-6e4a-4c0f-9603-8ffd9e737f92	true	userinfo.token.claim
d2423820-6e4a-4c0f-9603-8ffd9e737f92	profile	user.attribute
d2423820-6e4a-4c0f-9603-8ffd9e737f92	true	id.token.claim
d2423820-6e4a-4c0f-9603-8ffd9e737f92	true	access.token.claim
d2423820-6e4a-4c0f-9603-8ffd9e737f92	profile	claim.name
d2423820-6e4a-4c0f-9603-8ffd9e737f92	String	jsonType.label
f3d501ac-1037-4a31-a791-c39b7977391e	true	introspection.token.claim
f3d501ac-1037-4a31-a791-c39b7977391e	true	userinfo.token.claim
f3d501ac-1037-4a31-a791-c39b7977391e	middleName	user.attribute
f3d501ac-1037-4a31-a791-c39b7977391e	true	id.token.claim
f3d501ac-1037-4a31-a791-c39b7977391e	true	access.token.claim
f3d501ac-1037-4a31-a791-c39b7977391e	middle_name	claim.name
f3d501ac-1037-4a31-a791-c39b7977391e	String	jsonType.label
f97cbbf3-7f77-4fe0-a16b-cdbdd0f936c1	true	introspection.token.claim
f97cbbf3-7f77-4fe0-a16b-cdbdd0f936c1	true	userinfo.token.claim
f97cbbf3-7f77-4fe0-a16b-cdbdd0f936c1	username	user.attribute
f97cbbf3-7f77-4fe0-a16b-cdbdd0f936c1	true	id.token.claim
f97cbbf3-7f77-4fe0-a16b-cdbdd0f936c1	true	access.token.claim
f97cbbf3-7f77-4fe0-a16b-cdbdd0f936c1	preferred_username	claim.name
f97cbbf3-7f77-4fe0-a16b-cdbdd0f936c1	String	jsonType.label
775ef3f4-45f9-4b41-8874-818b2a19396b	true	introspection.token.claim
775ef3f4-45f9-4b41-8874-818b2a19396b	true	userinfo.token.claim
775ef3f4-45f9-4b41-8874-818b2a19396b	email	user.attribute
775ef3f4-45f9-4b41-8874-818b2a19396b	true	id.token.claim
775ef3f4-45f9-4b41-8874-818b2a19396b	true	access.token.claim
775ef3f4-45f9-4b41-8874-818b2a19396b	email	claim.name
775ef3f4-45f9-4b41-8874-818b2a19396b	String	jsonType.label
8191a1af-192b-4a28-9dff-e417c99831c5	true	introspection.token.claim
8191a1af-192b-4a28-9dff-e417c99831c5	true	userinfo.token.claim
8191a1af-192b-4a28-9dff-e417c99831c5	emailVerified	user.attribute
8191a1af-192b-4a28-9dff-e417c99831c5	true	id.token.claim
8191a1af-192b-4a28-9dff-e417c99831c5	true	access.token.claim
8191a1af-192b-4a28-9dff-e417c99831c5	email_verified	claim.name
8191a1af-192b-4a28-9dff-e417c99831c5	boolean	jsonType.label
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	formatted	user.attribute.formatted
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	country	user.attribute.country
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	true	introspection.token.claim
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	postal_code	user.attribute.postal_code
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	true	userinfo.token.claim
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	street	user.attribute.street
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	true	id.token.claim
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	region	user.attribute.region
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	true	access.token.claim
d0afc6b3-5153-4c00-8552-1a50deb8d8fb	locality	user.attribute.locality
1e2d43d9-af5e-4283-af17-ca474b75e64c	true	introspection.token.claim
1e2d43d9-af5e-4283-af17-ca474b75e64c	true	userinfo.token.claim
1e2d43d9-af5e-4283-af17-ca474b75e64c	phoneNumber	user.attribute
1e2d43d9-af5e-4283-af17-ca474b75e64c	true	id.token.claim
1e2d43d9-af5e-4283-af17-ca474b75e64c	true	access.token.claim
1e2d43d9-af5e-4283-af17-ca474b75e64c	phone_number	claim.name
1e2d43d9-af5e-4283-af17-ca474b75e64c	String	jsonType.label
6242d93d-306b-4c12-8787-4ee61373c691	true	introspection.token.claim
6242d93d-306b-4c12-8787-4ee61373c691	true	userinfo.token.claim
6242d93d-306b-4c12-8787-4ee61373c691	phoneNumberVerified	user.attribute
6242d93d-306b-4c12-8787-4ee61373c691	true	id.token.claim
6242d93d-306b-4c12-8787-4ee61373c691	true	access.token.claim
6242d93d-306b-4c12-8787-4ee61373c691	phone_number_verified	claim.name
6242d93d-306b-4c12-8787-4ee61373c691	boolean	jsonType.label
64165025-d40b-4514-a49b-d4ddf01ebcc8	true	introspection.token.claim
64165025-d40b-4514-a49b-d4ddf01ebcc8	true	multivalued
64165025-d40b-4514-a49b-d4ddf01ebcc8	foo	user.attribute
64165025-d40b-4514-a49b-d4ddf01ebcc8	true	access.token.claim
64165025-d40b-4514-a49b-d4ddf01ebcc8	realm_access.roles	claim.name
64165025-d40b-4514-a49b-d4ddf01ebcc8	String	jsonType.label
df8509cb-1eb5-4965-a008-3d367ca6e521	true	introspection.token.claim
df8509cb-1eb5-4965-a008-3d367ca6e521	true	access.token.claim
ffd7f622-577c-4614-ab46-70bc3335e53a	true	introspection.token.claim
ffd7f622-577c-4614-ab46-70bc3335e53a	true	multivalued
ffd7f622-577c-4614-ab46-70bc3335e53a	foo	user.attribute
ffd7f622-577c-4614-ab46-70bc3335e53a	true	access.token.claim
ffd7f622-577c-4614-ab46-70bc3335e53a	resource_access.${client_id}.roles	claim.name
ffd7f622-577c-4614-ab46-70bc3335e53a	String	jsonType.label
d8fe4384-80ea-44bc-b46b-0dc88bb1379c	true	introspection.token.claim
d8fe4384-80ea-44bc-b46b-0dc88bb1379c	true	access.token.claim
ad4304f7-6aaf-4fca-b964-2ac5910e1cec	true	introspection.token.claim
ad4304f7-6aaf-4fca-b964-2ac5910e1cec	true	userinfo.token.claim
ad4304f7-6aaf-4fca-b964-2ac5910e1cec	username	user.attribute
ad4304f7-6aaf-4fca-b964-2ac5910e1cec	true	id.token.claim
ad4304f7-6aaf-4fca-b964-2ac5910e1cec	true	access.token.claim
ad4304f7-6aaf-4fca-b964-2ac5910e1cec	upn	claim.name
ad4304f7-6aaf-4fca-b964-2ac5910e1cec	String	jsonType.label
f93e4070-eb0f-496e-968a-81c8dc6eca7a	true	introspection.token.claim
f93e4070-eb0f-496e-968a-81c8dc6eca7a	true	multivalued
f93e4070-eb0f-496e-968a-81c8dc6eca7a	foo	user.attribute
f93e4070-eb0f-496e-968a-81c8dc6eca7a	true	id.token.claim
f93e4070-eb0f-496e-968a-81c8dc6eca7a	true	access.token.claim
f93e4070-eb0f-496e-968a-81c8dc6eca7a	groups	claim.name
f93e4070-eb0f-496e-968a-81c8dc6eca7a	String	jsonType.label
570dfd3a-96e4-41ae-9108-95ccf41bc887	true	introspection.token.claim
570dfd3a-96e4-41ae-9108-95ccf41bc887	true	id.token.claim
570dfd3a-96e4-41ae-9108-95ccf41bc887	true	access.token.claim
50ce6ee4-3691-4ee3-b6ce-fb43dfb46009	true	introspection.token.claim
50ce6ee4-3691-4ee3-b6ce-fb43dfb46009	true	access.token.claim
a7878d4f-4d43-4146-af51-4f57e95b5f56	AUTH_TIME	user.session.note
a7878d4f-4d43-4146-af51-4f57e95b5f56	true	introspection.token.claim
a7878d4f-4d43-4146-af51-4f57e95b5f56	true	id.token.claim
a7878d4f-4d43-4146-af51-4f57e95b5f56	true	access.token.claim
a7878d4f-4d43-4146-af51-4f57e95b5f56	auth_time	claim.name
a7878d4f-4d43-4146-af51-4f57e95b5f56	long	jsonType.label
a6aeb7b8-bc37-4a60-9832-97b6a76054de	formatted	user.attribute.formatted
a6aeb7b8-bc37-4a60-9832-97b6a76054de	country	user.attribute.country
a6aeb7b8-bc37-4a60-9832-97b6a76054de	postal_code	user.attribute.postal_code
a6aeb7b8-bc37-4a60-9832-97b6a76054de	true	userinfo.token.claim
a6aeb7b8-bc37-4a60-9832-97b6a76054de	street	user.attribute.street
a6aeb7b8-bc37-4a60-9832-97b6a76054de	true	id.token.claim
a6aeb7b8-bc37-4a60-9832-97b6a76054de	region	user.attribute.region
a6aeb7b8-bc37-4a60-9832-97b6a76054de	true	access.token.claim
a6aeb7b8-bc37-4a60-9832-97b6a76054de	locality	user.attribute.locality
2d9e3356-8788-4424-84c4-a12f76293a6f	emailVerified	user.attribute
2d9e3356-8788-4424-84c4-a12f76293a6f	true	id.token.claim
2d9e3356-8788-4424-84c4-a12f76293a6f	true	access.token.claim
2d9e3356-8788-4424-84c4-a12f76293a6f	email_verified	claim.name
2d9e3356-8788-4424-84c4-a12f76293a6f	boolean	jsonType.label
2d9e3356-8788-4424-84c4-a12f76293a6f	true	userinfo.token.claim
bab774b3-8314-40f2-a41f-fcccd7deb674	email	user.attribute
bab774b3-8314-40f2-a41f-fcccd7deb674	true	id.token.claim
bab774b3-8314-40f2-a41f-fcccd7deb674	true	access.token.claim
bab774b3-8314-40f2-a41f-fcccd7deb674	email	claim.name
bab774b3-8314-40f2-a41f-fcccd7deb674	String	jsonType.label
bab774b3-8314-40f2-a41f-fcccd7deb674	true	userinfo.token.claim
5fd09068-46e1-4c22-987d-623fe225b54b	username	user.attribute
5fd09068-46e1-4c22-987d-623fe225b54b	true	id.token.claim
5fd09068-46e1-4c22-987d-623fe225b54b	true	access.token.claim
5fd09068-46e1-4c22-987d-623fe225b54b	upn	claim.name
5fd09068-46e1-4c22-987d-623fe225b54b	String	jsonType.label
5fd09068-46e1-4c22-987d-623fe225b54b	true	userinfo.token.claim
796c2625-ada3-4d42-8f44-79f692bbda3c	true	multivalued
796c2625-ada3-4d42-8f44-79f692bbda3c	true	userinfo.token.claim
796c2625-ada3-4d42-8f44-79f692bbda3c	foo	user.attribute
796c2625-ada3-4d42-8f44-79f692bbda3c	true	id.token.claim
796c2625-ada3-4d42-8f44-79f692bbda3c	true	access.token.claim
796c2625-ada3-4d42-8f44-79f692bbda3c	groups	claim.name
796c2625-ada3-4d42-8f44-79f692bbda3c	String	jsonType.label
43210eb4-93c6-4d30-ac2a-e0140a76129b	phoneNumber	user.attribute
43210eb4-93c6-4d30-ac2a-e0140a76129b	true	id.token.claim
43210eb4-93c6-4d30-ac2a-e0140a76129b	true	access.token.claim
43210eb4-93c6-4d30-ac2a-e0140a76129b	phone_number	claim.name
43210eb4-93c6-4d30-ac2a-e0140a76129b	String	jsonType.label
43210eb4-93c6-4d30-ac2a-e0140a76129b	true	userinfo.token.claim
acaa2512-f9b8-4b53-bfdb-42be2f978477	phoneNumberVerified	user.attribute
acaa2512-f9b8-4b53-bfdb-42be2f978477	true	id.token.claim
acaa2512-f9b8-4b53-bfdb-42be2f978477	true	access.token.claim
acaa2512-f9b8-4b53-bfdb-42be2f978477	phone_number_verified	claim.name
acaa2512-f9b8-4b53-bfdb-42be2f978477	boolean	jsonType.label
acaa2512-f9b8-4b53-bfdb-42be2f978477	true	userinfo.token.claim
0ca9e683-c7fa-4b38-9c0a-4321f71784b7	updatedAt	user.attribute
0ca9e683-c7fa-4b38-9c0a-4321f71784b7	true	id.token.claim
0ca9e683-c7fa-4b38-9c0a-4321f71784b7	true	access.token.claim
0ca9e683-c7fa-4b38-9c0a-4321f71784b7	updated_at	claim.name
0ca9e683-c7fa-4b38-9c0a-4321f71784b7	String	jsonType.label
0ca9e683-c7fa-4b38-9c0a-4321f71784b7	true	userinfo.token.claim
1d96db5d-4775-48a6-bcec-d6ea10417738	nickname	user.attribute
1d96db5d-4775-48a6-bcec-d6ea10417738	true	id.token.claim
1d96db5d-4775-48a6-bcec-d6ea10417738	true	access.token.claim
1d96db5d-4775-48a6-bcec-d6ea10417738	nickname	claim.name
1d96db5d-4775-48a6-bcec-d6ea10417738	String	jsonType.label
1d96db5d-4775-48a6-bcec-d6ea10417738	true	userinfo.token.claim
26e9d2ec-fc49-4665-a722-629eac00df8b	username	user.attribute
26e9d2ec-fc49-4665-a722-629eac00df8b	true	id.token.claim
26e9d2ec-fc49-4665-a722-629eac00df8b	true	access.token.claim
26e9d2ec-fc49-4665-a722-629eac00df8b	preferred_username	claim.name
26e9d2ec-fc49-4665-a722-629eac00df8b	String	jsonType.label
26e9d2ec-fc49-4665-a722-629eac00df8b	true	userinfo.token.claim
2ec10be3-6e2a-46b7-b3f5-7389174551f9	zoneinfo	user.attribute
2ec10be3-6e2a-46b7-b3f5-7389174551f9	true	id.token.claim
2ec10be3-6e2a-46b7-b3f5-7389174551f9	true	access.token.claim
2ec10be3-6e2a-46b7-b3f5-7389174551f9	zoneinfo	claim.name
2ec10be3-6e2a-46b7-b3f5-7389174551f9	String	jsonType.label
2ec10be3-6e2a-46b7-b3f5-7389174551f9	true	userinfo.token.claim
34b4c325-208e-438f-a615-e94d56d8f977	firstName	user.attribute
34b4c325-208e-438f-a615-e94d56d8f977	true	id.token.claim
34b4c325-208e-438f-a615-e94d56d8f977	true	access.token.claim
34b4c325-208e-438f-a615-e94d56d8f977	given_name	claim.name
34b4c325-208e-438f-a615-e94d56d8f977	String	jsonType.label
34b4c325-208e-438f-a615-e94d56d8f977	true	userinfo.token.claim
a85c0dc5-dfa0-4b9b-be42-1dbd101cec0d	website	user.attribute
a85c0dc5-dfa0-4b9b-be42-1dbd101cec0d	true	id.token.claim
a85c0dc5-dfa0-4b9b-be42-1dbd101cec0d	true	access.token.claim
a85c0dc5-dfa0-4b9b-be42-1dbd101cec0d	website	claim.name
a85c0dc5-dfa0-4b9b-be42-1dbd101cec0d	String	jsonType.label
a85c0dc5-dfa0-4b9b-be42-1dbd101cec0d	true	userinfo.token.claim
ab6be4d5-7bcc-4ba7-aeab-9aac80610bb9	picture	user.attribute
ab6be4d5-7bcc-4ba7-aeab-9aac80610bb9	true	id.token.claim
ab6be4d5-7bcc-4ba7-aeab-9aac80610bb9	true	access.token.claim
ab6be4d5-7bcc-4ba7-aeab-9aac80610bb9	picture	claim.name
ab6be4d5-7bcc-4ba7-aeab-9aac80610bb9	String	jsonType.label
ab6be4d5-7bcc-4ba7-aeab-9aac80610bb9	true	userinfo.token.claim
cdbfe8e2-5822-4b66-b57a-17557b629e1c	true	id.token.claim
cdbfe8e2-5822-4b66-b57a-17557b629e1c	true	access.token.claim
cdbfe8e2-5822-4b66-b57a-17557b629e1c	true	userinfo.token.claim
dcb1a529-3548-45a5-bdb6-6e6d48de6d8d	middleName	user.attribute
dcb1a529-3548-45a5-bdb6-6e6d48de6d8d	true	id.token.claim
dcb1a529-3548-45a5-bdb6-6e6d48de6d8d	true	access.token.claim
dcb1a529-3548-45a5-bdb6-6e6d48de6d8d	middle_name	claim.name
dcb1a529-3548-45a5-bdb6-6e6d48de6d8d	String	jsonType.label
dcb1a529-3548-45a5-bdb6-6e6d48de6d8d	true	userinfo.token.claim
e28fcb20-faf2-4765-af82-2dc60ea1c748	locale	user.attribute
e28fcb20-faf2-4765-af82-2dc60ea1c748	true	id.token.claim
e28fcb20-faf2-4765-af82-2dc60ea1c748	true	access.token.claim
e28fcb20-faf2-4765-af82-2dc60ea1c748	locale	claim.name
e28fcb20-faf2-4765-af82-2dc60ea1c748	String	jsonType.label
e28fcb20-faf2-4765-af82-2dc60ea1c748	true	userinfo.token.claim
e30606fa-4b37-4d2e-9487-53cb52b346cb	profile	user.attribute
e30606fa-4b37-4d2e-9487-53cb52b346cb	true	id.token.claim
e30606fa-4b37-4d2e-9487-53cb52b346cb	true	access.token.claim
e30606fa-4b37-4d2e-9487-53cb52b346cb	profile	claim.name
e30606fa-4b37-4d2e-9487-53cb52b346cb	String	jsonType.label
e30606fa-4b37-4d2e-9487-53cb52b346cb	true	userinfo.token.claim
e8b974b4-3a8d-47a6-995b-b30a48474432	lastName	user.attribute
e8b974b4-3a8d-47a6-995b-b30a48474432	true	id.token.claim
e8b974b4-3a8d-47a6-995b-b30a48474432	true	access.token.claim
e8b974b4-3a8d-47a6-995b-b30a48474432	family_name	claim.name
e8b974b4-3a8d-47a6-995b-b30a48474432	String	jsonType.label
e8b974b4-3a8d-47a6-995b-b30a48474432	true	userinfo.token.claim
eea215b7-cb99-4399-bb0c-123cde58f5c9	birthdate	user.attribute
eea215b7-cb99-4399-bb0c-123cde58f5c9	true	id.token.claim
eea215b7-cb99-4399-bb0c-123cde58f5c9	true	access.token.claim
eea215b7-cb99-4399-bb0c-123cde58f5c9	birthdate	claim.name
eea215b7-cb99-4399-bb0c-123cde58f5c9	String	jsonType.label
eea215b7-cb99-4399-bb0c-123cde58f5c9	true	userinfo.token.claim
f869f6da-8828-45db-bbbf-78acad53d5b3	gender	user.attribute
f869f6da-8828-45db-bbbf-78acad53d5b3	true	id.token.claim
f869f6da-8828-45db-bbbf-78acad53d5b3	true	access.token.claim
f869f6da-8828-45db-bbbf-78acad53d5b3	gender	claim.name
f869f6da-8828-45db-bbbf-78acad53d5b3	String	jsonType.label
f869f6da-8828-45db-bbbf-78acad53d5b3	true	userinfo.token.claim
518e4f0c-ab07-44f4-b28f-0f30e4ce2b52	false	single
518e4f0c-ab07-44f4-b28f-0f30e4ce2b52	Basic	attribute.nameformat
518e4f0c-ab07-44f4-b28f-0f30e4ce2b52	Role	attribute.name
ddfe38a1-e9f2-44db-b8ff-e58473e9a11b	foo	user.attribute
ddfe38a1-e9f2-44db-b8ff-e58473e9a11b	true	access.token.claim
ddfe38a1-e9f2-44db-b8ff-e58473e9a11b	resource_access.${client_id}.roles	claim.name
ddfe38a1-e9f2-44db-b8ff-e58473e9a11b	String	jsonType.label
ddfe38a1-e9f2-44db-b8ff-e58473e9a11b	true	multivalued
fe1dd444-3eda-475f-b83b-37a12e2b4ecd	foo	user.attribute
fe1dd444-3eda-475f-b83b-37a12e2b4ecd	true	access.token.claim
fe1dd444-3eda-475f-b83b-37a12e2b4ecd	realm_access.roles	claim.name
fe1dd444-3eda-475f-b83b-37a12e2b4ecd	String	jsonType.label
fe1dd444-3eda-475f-b83b-37a12e2b4ecd	true	multivalued
6bdac142-88ae-4aee-8ca0-4d7ce4f1d691	locale	user.attribute
6bdac142-88ae-4aee-8ca0-4d7ce4f1d691	true	id.token.claim
6bdac142-88ae-4aee-8ca0-4d7ce4f1d691	true	access.token.claim
6bdac142-88ae-4aee-8ca0-4d7ce4f1d691	locale	claim.name
6bdac142-88ae-4aee-8ca0-4d7ce4f1d691	String	jsonType.label
6bdac142-88ae-4aee-8ca0-4d7ce4f1d691	true	userinfo.token.claim
f44bd93d-e982-43fa-b421-0b79d9869601	true	introspection.token.claim
f44bd93d-e982-43fa-b421-0b79d9869601	true	id.token.claim
f44bd93d-e982-43fa-b421-0b79d9869601	true	access.token.claim
2a9fd705-dfd7-4aac-b3a5-77fa126763d8	AUTH_TIME	user.session.note
2a9fd705-dfd7-4aac-b3a5-77fa126763d8	true	introspection.token.claim
2a9fd705-dfd7-4aac-b3a5-77fa126763d8	true	id.token.claim
2a9fd705-dfd7-4aac-b3a5-77fa126763d8	true	access.token.claim
2a9fd705-dfd7-4aac-b3a5-77fa126763d8	auth_time	claim.name
2a9fd705-dfd7-4aac-b3a5-77fa126763d8	long	jsonType.label
3382009a-cdc1-4072-be30-e7d121bca8a8	true	introspection.token.claim
3382009a-cdc1-4072-be30-e7d121bca8a8	true	access.token.claim
778812a5-b4e8-4243-aace-55a8ab1093ce	client_id	user.session.note
778812a5-b4e8-4243-aace-55a8ab1093ce	true	introspection.token.claim
778812a5-b4e8-4243-aace-55a8ab1093ce	true	id.token.claim
778812a5-b4e8-4243-aace-55a8ab1093ce	true	access.token.claim
778812a5-b4e8-4243-aace-55a8ab1093ce	client_id	claim.name
778812a5-b4e8-4243-aace-55a8ab1093ce	String	jsonType.label
a4907885-3bee-4de6-b550-890bf8089024	clientAddress	user.session.note
a4907885-3bee-4de6-b550-890bf8089024	true	introspection.token.claim
a4907885-3bee-4de6-b550-890bf8089024	true	id.token.claim
a4907885-3bee-4de6-b550-890bf8089024	true	access.token.claim
a4907885-3bee-4de6-b550-890bf8089024	clientAddress	claim.name
a4907885-3bee-4de6-b550-890bf8089024	String	jsonType.label
bd585043-6eee-4590-abf6-07b559c9a643	clientHost	user.session.note
bd585043-6eee-4590-abf6-07b559c9a643	true	introspection.token.claim
bd585043-6eee-4590-abf6-07b559c9a643	true	id.token.claim
bd585043-6eee-4590-abf6-07b559c9a643	true	access.token.claim
bd585043-6eee-4590-abf6-07b559c9a643	clientHost	claim.name
bd585043-6eee-4590-abf6-07b559c9a643	String	jsonType.label
b15a7ef8-784d-459a-a70f-50b113d13d3a	clientHost	user.session.note
b15a7ef8-784d-459a-a70f-50b113d13d3a	true	introspection.token.claim
b15a7ef8-784d-459a-a70f-50b113d13d3a	true	id.token.claim
b15a7ef8-784d-459a-a70f-50b113d13d3a	true	access.token.claim
b15a7ef8-784d-459a-a70f-50b113d13d3a	clientHost	claim.name
b15a7ef8-784d-459a-a70f-50b113d13d3a	String	jsonType.label
ecf1500f-a4b4-4e9b-8b3c-3136cea573d6	clientAddress	user.session.note
ecf1500f-a4b4-4e9b-8b3c-3136cea573d6	true	introspection.token.claim
ecf1500f-a4b4-4e9b-8b3c-3136cea573d6	true	id.token.claim
ecf1500f-a4b4-4e9b-8b3c-3136cea573d6	true	access.token.claim
ecf1500f-a4b4-4e9b-8b3c-3136cea573d6	clientAddress	claim.name
ecf1500f-a4b4-4e9b-8b3c-3136cea573d6	String	jsonType.label
f8978f74-e14c-4579-b5bc-a685b3071146	client_id	user.session.note
f8978f74-e14c-4579-b5bc-a685b3071146	true	introspection.token.claim
f8978f74-e14c-4579-b5bc-a685b3071146	true	id.token.claim
f8978f74-e14c-4579-b5bc-a685b3071146	true	access.token.claim
f8978f74-e14c-4579-b5bc-a685b3071146	client_id	claim.name
f8978f74-e14c-4579-b5bc-a685b3071146	String	jsonType.label
\.


--
-- Data for Name: radius_dm_client_end_session; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.radius_dm_client_end_session (session_id, end_cause, end_date, modify_date) FROM stdin;
7047fe8a-8309-4134-9e13-878f31992e99	User-Request	2027-01-02 09:38:42.263	2027-01-02 09:38:42.263
\.


--
-- Data for Name: radius_dm_keycloak_end_session; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.radius_dm_keycloak_end_session (session_id, end_date, modify_date, end_status, end_message, end_attempts) FROM stdin;
\.


--
-- Data for Name: radius_dm_session; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.radius_dm_session (session_id, client_id, user_id, realm_id, keycloak_session_id, remote_address, user_name, nas_port, nas_port_type, nas_ip_address, framed_ip_address, calling_station_id, created_date, secret, radius_session_id, modify_date, called_station_id) FROM stdin;
1b87ca50-5edf-4a05-ad6e-71dc65740ced	fda0b782-e19a-45f0-b99b-83aa08745e6d	bd56fd1c-52f0-43fa-99d9-7ebfd7192854	Radius-Realm-example	3b6f01af-15cc-4155-ba16-28b29d2370f1	nas.radius1x	testUser	7	Wireless-802.11	10.1.2.3	10.77.0.9	AA-BB-CC-DD-EE-01	2027-01-02 09:38:42.115	secret-of-1x-0123456789	1x-disconnect	2027-01-02 09:38:42.115	11-22-33-44-55-66:office
28d467ee-4ee3-41c6-aae7-44e19cd18cb5	fda0b782-e19a-45f0-b99b-83aa08745e6d	bd56fd1c-52f0-43fa-99d9-7ebfd7192854	Radius-Realm-example	b3bfc5af-3101-470f-8aec-61b9546076b9	nas.radius1x	testUser	7	Wireless-802.11	10.1.2.3	10.77.0.9	AA-BB-CC-DD-EE-01	2027-01-02 09:38:42.166	secret-of-1x-0123456789	1x-stop	2027-01-02 09:38:42.166	11-22-33-44-55-66:office
7047fe8a-8309-4134-9e13-878f31992e99	fda0b782-e19a-45f0-b99b-83aa08745e6d	bd56fd1c-52f0-43fa-99d9-7ebfd7192854	Radius-Realm-example	66c53ba2-cb55-4835-bd94-4839a5823f2a	nas.radius1x	testUser	7	Wireless-802.11	10.1.2.3	10.77.0.9	AA-BB-CC-DD-EE-01	2027-01-02 09:38:42.213	secret-of-1x-0123456789	1x-ended	2027-01-02 09:38:42.213	11-22-33-44-55-66:office
\.


--
-- Data for Name: realm; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm (id, access_code_lifespan, user_action_lifespan, access_token_lifespan, account_theme, admin_theme, email_theme, enabled, events_enabled, events_expiration, login_theme, name, not_before, password_policy, registration_allowed, remember_me, reset_password_allowed, social, ssl_required, sso_idle_timeout, sso_max_lifespan, update_profile_on_soc_login, verify_email, master_admin_client, login_lifespan, internationalization_enabled, default_locale, reg_email_as_username, admin_events_enabled, admin_events_details_enabled, edit_username_allowed, otp_policy_counter, otp_policy_window, otp_policy_period, otp_policy_digits, otp_policy_alg, otp_policy_type, browser_flow, registration_flow, direct_grant_flow, reset_credentials_flow, client_auth_flow, offline_session_idle_timeout, revoke_refresh_token, access_token_life_implicit, login_with_email_allowed, duplicate_emails_allowed, docker_auth_flow, refresh_token_max_reuse, allow_user_managed_access, sso_max_lifespan_remember_me, sso_idle_timeout_remember_me, default_role) FROM stdin;
6e7005ce-2363-46d3-a3c3-308d1f95af41	60	300	60	\N	\N	\N	t	f	0	\N	master	0	\N	f	f	f	f	EXTERNAL	1800	36000	f	f	41ce13ab-ff09-40f9-a3df-ebbfca866235	1800	f	\N	f	f	f	f	0	1	30	6	HmacSHA1	totp	16cefc04-0a62-4f0f-bdfc-54da3cc2f46e	e4ab1330-e705-4ecf-97f6-e6b7c6273364	54933e3d-9145-40b2-a199-033325973fa7	7e067a90-0d56-41cf-a935-4ce1349ada64	7e235e25-7fcb-4de1-9a5f-0bed41461c6a	2592000	f	900	t	f	0a00994e-9410-4841-b20e-64794235e507	0	f	0	0	87927e82-67dd-487a-bff8-f0bdc6354128
Radius-Realm-example	60	300	300	\N	radius	\N	t	f	0	\N	Radius-Realm-example	0	\N	f	f	f	f	EXTERNAL	1800	36000	f	f	00a239e2-8856-449c-a1af-70f41028473f	1800	f	en	f	f	f	f	0	1	30	6	HmacSHA1	totp	ab00829e-254e-429f-9277-3d5e068eda96	6cca2a92-77c3-4799-a674-5f3b25e190b2	c60ae50e-e5e5-443f-aa2e-27ac4b41bfad	d1681f1c-e954-4f10-beb4-cdedf0715291	7f01b0e6-54af-4037-93db-d1212c56c75d	2592000	f	900	t	f	bb634755-d046-4dc8-a915-9436a3626312	0	f	0	0	121d0294-a0fa-454b-a11b-88de19bc6d48
\.


--
-- Data for Name: realm_attribute; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm_attribute (name, realm_id, value) FROM stdin;
_browser_header.contentSecurityPolicyReportOnly	6e7005ce-2363-46d3-a3c3-308d1f95af41	
_browser_header.xContentTypeOptions	6e7005ce-2363-46d3-a3c3-308d1f95af41	nosniff
_browser_header.referrerPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	no-referrer
_browser_header.xRobotsTag	6e7005ce-2363-46d3-a3c3-308d1f95af41	none
_browser_header.xFrameOptions	6e7005ce-2363-46d3-a3c3-308d1f95af41	SAMEORIGIN
_browser_header.contentSecurityPolicy	6e7005ce-2363-46d3-a3c3-308d1f95af41	frame-src 'self'; frame-ancestors 'self'; object-src 'none';
_browser_header.xXSSProtection	6e7005ce-2363-46d3-a3c3-308d1f95af41	1; mode=block
_browser_header.strictTransportSecurity	6e7005ce-2363-46d3-a3c3-308d1f95af41	max-age=31536000; includeSubDomains
bruteForceProtected	6e7005ce-2363-46d3-a3c3-308d1f95af41	false
permanentLockout	6e7005ce-2363-46d3-a3c3-308d1f95af41	false
maxTemporaryLockouts	6e7005ce-2363-46d3-a3c3-308d1f95af41	0
maxFailureWaitSeconds	6e7005ce-2363-46d3-a3c3-308d1f95af41	900
minimumQuickLoginWaitSeconds	6e7005ce-2363-46d3-a3c3-308d1f95af41	60
waitIncrementSeconds	6e7005ce-2363-46d3-a3c3-308d1f95af41	60
quickLoginCheckMilliSeconds	6e7005ce-2363-46d3-a3c3-308d1f95af41	1000
maxDeltaTimeSeconds	6e7005ce-2363-46d3-a3c3-308d1f95af41	43200
failureFactor	6e7005ce-2363-46d3-a3c3-308d1f95af41	30
realmReusableOtpCode	6e7005ce-2363-46d3-a3c3-308d1f95af41	false
firstBrokerLoginFlowId	6e7005ce-2363-46d3-a3c3-308d1f95af41	bd420819-c758-40e4-9052-1db3f018a89d
displayName	6e7005ce-2363-46d3-a3c3-308d1f95af41	Keycloak
displayNameHtml	6e7005ce-2363-46d3-a3c3-308d1f95af41	<div class="kc-logo-text"><span>Keycloak</span></div>
defaultSignatureAlgorithm	6e7005ce-2363-46d3-a3c3-308d1f95af41	RS256
offlineSessionMaxLifespanEnabled	6e7005ce-2363-46d3-a3c3-308d1f95af41	false
offlineSessionMaxLifespan	6e7005ce-2363-46d3-a3c3-308d1f95af41	5184000
_browser_header.contentSecurityPolicyReportOnly	Radius-Realm-example	
_browser_header.xContentTypeOptions	Radius-Realm-example	nosniff
_browser_header.referrerPolicy	Radius-Realm-example	no-referrer
_browser_header.xRobotsTag	Radius-Realm-example	none
_browser_header.xFrameOptions	Radius-Realm-example	SAMEORIGIN
_browser_header.contentSecurityPolicy	Radius-Realm-example	frame-src 'self'; frame-ancestors 'self'; object-src 'none';
_browser_header.xXSSProtection	Radius-Realm-example	1; mode=block
_browser_header.strictTransportSecurity	Radius-Realm-example	max-age=31536000; includeSubDomains
bruteForceProtected	Radius-Realm-example	false
permanentLockout	Radius-Realm-example	false
maxTemporaryLockouts	Radius-Realm-example	0
maxFailureWaitSeconds	Radius-Realm-example	900
minimumQuickLoginWaitSeconds	Radius-Realm-example	60
waitIncrementSeconds	Radius-Realm-example	60
quickLoginCheckMilliSeconds	Radius-Realm-example	1000
maxDeltaTimeSeconds	Radius-Realm-example	43200
failureFactor	Radius-Realm-example	30
realmReusableOtpCode	Radius-Realm-example	false
defaultSignatureAlgorithm	Radius-Realm-example	RS256
offlineSessionMaxLifespanEnabled	Radius-Realm-example	false
offlineSessionMaxLifespan	Radius-Realm-example	5184000
clientSessionIdleTimeout	Radius-Realm-example	0
clientSessionMaxLifespan	Radius-Realm-example	0
actionTokenGeneratedByAdminLifespan	Radius-Realm-example	43200
actionTokenGeneratedByUserLifespan	Radius-Realm-example	300
oauth2DeviceCodeLifespan	Radius-Realm-example	600
oauth2DevicePollingInterval	Radius-Realm-example	5
webAuthnPolicyRpEntityName	Radius-Realm-example	keycloak
webAuthnPolicySignatureAlgorithms	Radius-Realm-example	ES256
webAuthnPolicyRpId	Radius-Realm-example	
webAuthnPolicyAttestationConveyancePreference	Radius-Realm-example	not specified
webAuthnPolicyAuthenticatorAttachment	Radius-Realm-example	not specified
webAuthnPolicyRequireResidentKey	Radius-Realm-example	not specified
webAuthnPolicyUserVerificationRequirement	Radius-Realm-example	not specified
webAuthnPolicyCreateTimeout	Radius-Realm-example	0
webAuthnPolicyAvoidSameAuthenticatorRegister	Radius-Realm-example	false
webAuthnPolicyRpEntityNamePasswordless	Radius-Realm-example	keycloak
webAuthnPolicySignatureAlgorithmsPasswordless	Radius-Realm-example	ES256
webAuthnPolicyRpIdPasswordless	Radius-Realm-example	
webAuthnPolicyAttestationConveyancePreferencePasswordless	Radius-Realm-example	not specified
webAuthnPolicyAuthenticatorAttachmentPasswordless	Radius-Realm-example	not specified
webAuthnPolicyRequireResidentKeyPasswordless	Radius-Realm-example	not specified
webAuthnPolicyUserVerificationRequirementPasswordless	Radius-Realm-example	not specified
webAuthnPolicyCreateTimeoutPasswordless	Radius-Realm-example	0
webAuthnPolicyAvoidSameAuthenticatorRegisterPasswordless	Radius-Realm-example	false
cibaBackchannelTokenDeliveryMode	Radius-Realm-example	poll
cibaExpiresIn	Radius-Realm-example	120
cibaInterval	Radius-Realm-example	5
cibaAuthRequestedUserHint	Radius-Realm-example	login_hint
parRequestUriLifespan	Radius-Realm-example	60
firstBrokerLoginFlowId	Radius-Realm-example	a89516b8-0952-433a-8f72-a503bb505c60
\.


--
-- Data for Name: realm_default_groups; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm_default_groups (realm_id, group_id) FROM stdin;
\.


--
-- Data for Name: realm_enabled_event_types; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm_enabled_event_types (realm_id, value) FROM stdin;
\.


--
-- Data for Name: realm_events_listeners; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm_events_listeners (realm_id, value) FROM stdin;
6e7005ce-2363-46d3-a3c3-308d1f95af41	jboss-logging
Radius-Realm-example	jboss-logging
\.


--
-- Data for Name: realm_localizations; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm_localizations (realm_id, locale, texts) FROM stdin;
\.


--
-- Data for Name: realm_required_credential; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm_required_credential (type, form_label, input, secret, realm_id) FROM stdin;
password	password	t	t	6e7005ce-2363-46d3-a3c3-308d1f95af41
password	password	t	t	Radius-Realm-example
\.


--
-- Data for Name: realm_smtp_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm_smtp_config (realm_id, value, name) FROM stdin;
\.


--
-- Data for Name: realm_supported_locales; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.realm_supported_locales (realm_id, value) FROM stdin;
Radius-Realm-example	de
Radius-Realm-example	no
Radius-Realm-example	ru
Radius-Realm-example	sv
Radius-Realm-example	pt-BR
Radius-Realm-example	lt
Radius-Realm-example	en
Radius-Realm-example	it
Radius-Realm-example	fr
Radius-Realm-example	zh-CN
Radius-Realm-example	es
Radius-Realm-example	ja
Radius-Realm-example	sk
Radius-Realm-example	pl
Radius-Realm-example	ca
Radius-Realm-example	nl
Radius-Realm-example	tr
\.


--
-- Data for Name: redirect_uris; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.redirect_uris (client_id, value) FROM stdin;
0d3990bb-7b28-4ce5-b51a-fa6a2b21262b	/realms/master/account/*
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	/realms/master/account/*
05f05787-361c-4835-a2d9-512f09f2fa77	/admin/master/console/*
f55c2b51-02b8-4800-96ab-ed7d2281e203	/realms/Radius-Realm-example/account/*
608e9063-aaa1-48e5-881c-c571b91b7d0b	/realms/Radius-Realm-example/account/*
fda0b782-e19a-45f0-b99b-83aa08745e6d	*
044c4805-aa31-46dc-8c26-ea4f8629ca3b	/admin/Radius-Realm-example/console/*
\.


--
-- Data for Name: required_action_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.required_action_config (required_action_id, value, name) FROM stdin;
\.


--
-- Data for Name: required_action_provider; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.required_action_provider (id, alias, name, realm_id, enabled, default_action, provider_id, priority) FROM stdin;
ab8af9bb-5bb2-4e54-b3c8-aaa4759c78b5	VERIFY_EMAIL	Verify Email	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	VERIFY_EMAIL	50
6d153539-2341-4589-9f8c-6b646d4de588	UPDATE_PROFILE	Update Profile	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	UPDATE_PROFILE	40
f534b2d0-d336-44c0-a3ef-3de1a54ee33b	CONFIGURE_TOTP	Configure OTP	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	CONFIGURE_TOTP	10
59fc2ab8-ba45-4c0b-b33e-3d07c03e450f	UPDATE_PASSWORD	Update Password	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	UPDATE_PASSWORD	30
b52eb34d-4d05-4dd1-9fa1-78ce40a81028	TERMS_AND_CONDITIONS	Terms and Conditions	6e7005ce-2363-46d3-a3c3-308d1f95af41	f	f	TERMS_AND_CONDITIONS	20
01caa049-7f63-442c-9b66-3a24256f0914	delete_account	Delete Account	6e7005ce-2363-46d3-a3c3-308d1f95af41	f	f	delete_account	60
cd7235bd-29cf-406d-839d-4f4cbc9aa762	delete_credential	Delete Credential	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	delete_credential	100
00886b5f-3b83-4531-815e-98e983ec1f35	update_user_locale	Update User Locale	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	update_user_locale	1000
4f0a962b-9797-489e-b98e-2f8a115943af	webauthn-register	Webauthn Register	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	webauthn-register	70
016232ee-1c15-48d3-ae6e-b593a04502c1	webauthn-register-passwordless	Webauthn Register Passwordless	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	webauthn-register-passwordless	80
101cd10b-e2d6-498d-8c94-51073daf56d3	VERIFY_PROFILE	Verify Profile	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	VERIFY_PROFILE	90
5e48800e-a26e-4a18-ab0e-c18138df0a1e	UPDATE_RADIUS_PASSWORD	Update Radius Password	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	UPDATE_RADIUS_PASSWORD	30
369783c3-e393-423c-a650-2009c59bcf74	CONFIGURE_TOTP	Configure OTP	Radius-Realm-example	t	f	CONFIGURE_TOTP	10
0e7e2213-3887-4797-b500-d323ebcbc486	TERMS_AND_CONDITIONS	Terms and Conditions	Radius-Realm-example	f	f	TERMS_AND_CONDITIONS	20
abaf6f6d-33ef-4865-920c-7723132cbe25	UPDATE_PASSWORD	Update Password	Radius-Realm-example	t	f	UPDATE_PASSWORD	30
ef87713b-dc1c-4812-ba1f-6d1c92f241b1	UPDATE_RADIUS_PASSWORD	Update Radius Password	Radius-Realm-example	t	f	UPDATE_RADIUS_PASSWORD	30
58d6b035-2c03-46f6-b85b-cb2eb40eee45	UPDATE_PROFILE	Update Profile	Radius-Realm-example	t	f	UPDATE_PROFILE	40
bb163506-0c04-4a85-b768-82b95fbd955d	VERIFY_EMAIL	Verify Email	Radius-Realm-example	t	f	VERIFY_EMAIL	50
6f285b79-b191-44fa-9568-925b56187776	update_user_locale	Update User Locale	Radius-Realm-example	t	f	update_user_locale	1000
6456d3a9-e6e6-4560-9186-8af481af6199	delete_account	Delete Account	Radius-Realm-example	f	f	delete_account	60
b7cd9a8f-46bf-418d-b779-d437b2ed2f2d	delete_credential	Delete Credential	Radius-Realm-example	t	f	delete_credential	100
29bc187c-9376-4e4a-82a3-d97d2614b04c	idp_link	Linking Identity Provider	6e7005ce-2363-46d3-a3c3-308d1f95af41	t	f	idp_link	120
ff02c365-a595-4edd-b7d8-eeb51bd25684	idp_link	Linking Identity Provider	Radius-Realm-example	t	f	idp_link	120
\.


--
-- Data for Name: resource_attribute; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_attribute (id, name, value, resource_id) FROM stdin;
\.


--
-- Data for Name: resource_policy; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_policy (resource_id, policy_id) FROM stdin;
\.


--
-- Data for Name: resource_scope; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_scope (resource_id, scope_id) FROM stdin;
\.


--
-- Data for Name: resource_server; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_server (id, allow_rs_remote_mgmt, policy_enforce_mode, decision_strategy) FROM stdin;
\.


--
-- Data for Name: resource_server_perm_ticket; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_server_perm_ticket (id, owner, requester, created_timestamp, granted_timestamp, resource_id, scope_id, resource_server_id, policy_id) FROM stdin;
\.


--
-- Data for Name: resource_server_policy; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_server_policy (id, name, description, type, decision_strategy, logic, resource_server_id, owner) FROM stdin;
\.


--
-- Data for Name: resource_server_resource; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_server_resource (id, name, type, icon_uri, owner, resource_server_id, owner_managed_access, display_name) FROM stdin;
\.


--
-- Data for Name: resource_server_scope; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_server_scope (id, name, icon_uri, resource_server_id, display_name) FROM stdin;
\.


--
-- Data for Name: resource_uris; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.resource_uris (resource_id, value) FROM stdin;
\.


--
-- Data for Name: revoked_token; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.revoked_token (id, expire) FROM stdin;
\.


--
-- Data for Name: role_attribute; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.role_attribute (id, role_id, name, value) FROM stdin;
fdeba37c-e08a-4426-97a8-ffd255634f38	638a812d-9ce1-4dfe-ba89-020c9cfe6ab0	ACCEPT_NAS-IP-Address	192.168.88.1
0793c4b0-8a4c-4a1c-9fd5-af6b4024e903	d4c3bda9-3dec-4891-b5bf-ac0ab7feba57	REJECT_NAS-IP-Address	192.168.88.1
\.


--
-- Data for Name: scope_mapping; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.scope_mapping (client_id, role_id) FROM stdin;
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	b17caa4e-7aaa-4e3a-a202-54ece4514bb8
bf2d233a-53d9-40eb-9cd8-6f98a39f226d	438a381f-1f71-41d2-a335-7428393362d3
608e9063-aaa1-48e5-881c-c571b91b7d0b	c8656812-c12a-46ca-ab53-781a8b114b94
608e9063-aaa1-48e5-881c-c571b91b7d0b	edac04d9-fedc-4431-8f18-0c655da45b62
\.


--
-- Data for Name: scope_policy; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.scope_policy (scope_id, policy_id) FROM stdin;
\.


--
-- Data for Name: server_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.server_config (server_config_key, value, version) FROM stdin;
\.


--
-- Data for Name: user_attribute; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_attribute (name, value, user_id, id, long_value_hash, long_value_hash_lower_case, long_value) FROM stdin;
\.


--
-- Data for Name: user_consent; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_consent (id, client_id, user_id, created_date, last_updated_date, client_storage_provider, external_client_id) FROM stdin;
\.


--
-- Data for Name: user_consent_client_scope; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_consent_client_scope (user_consent_id, scope_id) FROM stdin;
\.


--
-- Data for Name: user_entity; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_entity (id, email, email_constraint, email_verified, enabled, federation_link, first_name, last_name, realm_id, username, created_timestamp, service_account_client_link, not_before) FROM stdin;
bd56fd1c-52f0-43fa-99d9-7ebfd7192854	example-user@radius-example	example-user@radius-example	f	t	\N	Radius	User	Radius-Realm-example	testuser	\N	\N	0
a76139fd-4676-464b-97a8-dbe9dfee358d	rejectuser@radius-example	rejectuser@radius-example	f	t	\N	Radius	reject-User	Radius-Realm-example	rejectuser	\N	\N	0
b9f4aedd-cfd0-4afb-a38d-5940782f4e91	acceptuser@radius-example	acceptuser@radius-example	f	t	\N	Radius	accept-User	Radius-Realm-example	acceptuser	\N	\N	0
fbe40752-54fe-4965-8c78-e5112ab52108	\N	fe065123-75b7-451f-9cab-6fd110397a7a	f	t	\N	\N	\N	6e7005ce-2363-46d3-a3c3-308d1f95af41	it-admin	1798882719946	\N	0
\.


--
-- Data for Name: user_federation_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_federation_config (user_federation_provider_id, value, name) FROM stdin;
\.


--
-- Data for Name: user_federation_mapper; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_federation_mapper (id, name, federation_provider_id, federation_mapper_type, realm_id) FROM stdin;
\.


--
-- Data for Name: user_federation_mapper_config; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_federation_mapper_config (user_federation_mapper_id, value, name) FROM stdin;
\.


--
-- Data for Name: user_federation_provider; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_federation_provider (id, changed_sync_period, display_name, full_sync_period, last_sync, priority, provider_name, realm_id) FROM stdin;
\.


--
-- Data for Name: user_group_membership; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_group_membership (group_id, user_id, membership_type) FROM stdin;
\.


--
-- Data for Name: user_required_action; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_required_action (user_id, required_action) FROM stdin;
a76139fd-4676-464b-97a8-dbe9dfee358d	UPDATE_RADIUS_PASSWORD
b9f4aedd-cfd0-4afb-a38d-5940782f4e91	UPDATE_RADIUS_PASSWORD
\.


--
-- Data for Name: user_role_mapping; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.user_role_mapping (role_id, user_id) FROM stdin;
6e6c2163-e5ca-4047-84eb-849f2c37d1e9	bd56fd1c-52f0-43fa-99d9-7ebfd7192854
c8656812-c12a-46ca-ab53-781a8b114b94	bd56fd1c-52f0-43fa-99d9-7ebfd7192854
a7f44d78-f3f4-446b-acc3-fdf0fabd5d19	a76139fd-4676-464b-97a8-dbe9dfee358d
6f8976a0-3d4f-4ac6-9731-cab11f96b5e8	a76139fd-4676-464b-97a8-dbe9dfee358d
d4c3bda9-3dec-4891-b5bf-ac0ab7feba57	a76139fd-4676-464b-97a8-dbe9dfee358d
6e6c2163-e5ca-4047-84eb-849f2c37d1e9	a76139fd-4676-464b-97a8-dbe9dfee358d
c8656812-c12a-46ca-ab53-781a8b114b94	a76139fd-4676-464b-97a8-dbe9dfee358d
a7f44d78-f3f4-446b-acc3-fdf0fabd5d19	b9f4aedd-cfd0-4afb-a38d-5940782f4e91
6f8976a0-3d4f-4ac6-9731-cab11f96b5e8	b9f4aedd-cfd0-4afb-a38d-5940782f4e91
638a812d-9ce1-4dfe-ba89-020c9cfe6ab0	b9f4aedd-cfd0-4afb-a38d-5940782f4e91
6e6c2163-e5ca-4047-84eb-849f2c37d1e9	b9f4aedd-cfd0-4afb-a38d-5940782f4e91
c8656812-c12a-46ca-ab53-781a8b114b94	b9f4aedd-cfd0-4afb-a38d-5940782f4e91
87927e82-67dd-487a-bff8-f0bdc6354128	fbe40752-54fe-4965-8c78-e5112ab52108
5b79b1bb-3f4b-491f-93e9-292199f1cc56	fbe40752-54fe-4965-8c78-e5112ab52108
\.


--
-- Data for Name: web_origins; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.web_origins (client_id, value) FROM stdin;
05f05787-361c-4835-a2d9-512f09f2fa77	+
044c4805-aa31-46dc-8c26-ea4f8629ca3b	+
\.


--
-- Data for Name: workflow_state; Type: TABLE DATA; Schema: public; Owner: -
--

COPY public.workflow_state (execution_id, resource_id, workflow_id, resource_type, scheduled_step_id, scheduled_step_timestamp) FROM stdin;
\.


--
-- Name: org_domain ORG_DOMAIN_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.org_domain
    ADD CONSTRAINT "ORG_DOMAIN_pkey" PRIMARY KEY (id, name);


--
-- Name: org ORG_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.org
    ADD CONSTRAINT "ORG_pkey" PRIMARY KEY (id);


--
-- Name: server_config SERVER_CONFIG_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.server_config
    ADD CONSTRAINT "SERVER_CONFIG_pkey" PRIMARY KEY (server_config_key);


--
-- Name: keycloak_role UK_J3RWUVD56ONTGSUHOGM184WW2-2; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keycloak_role
    ADD CONSTRAINT "UK_J3RWUVD56ONTGSUHOGM184WW2-2" UNIQUE (name, client_realm_constraint);


--
-- Name: client_auth_flow_bindings c_cli_flow_bind; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_auth_flow_bindings
    ADD CONSTRAINT c_cli_flow_bind PRIMARY KEY (client_id, binding_name);


--
-- Name: client_scope_client c_cli_scope_bind; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_scope_client
    ADD CONSTRAINT c_cli_scope_bind PRIMARY KEY (client_id, scope_id);


--
-- Name: client_initial_access cnstr_client_init_acc_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_initial_access
    ADD CONSTRAINT cnstr_client_init_acc_pk PRIMARY KEY (id);


--
-- Name: realm_default_groups con_group_id_def_groups; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_default_groups
    ADD CONSTRAINT con_group_id_def_groups UNIQUE (group_id);


--
-- Name: broker_link constr_broker_link_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.broker_link
    ADD CONSTRAINT constr_broker_link_pk PRIMARY KEY (identity_provider, user_id);


--
-- Name: component_config constr_component_config_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.component_config
    ADD CONSTRAINT constr_component_config_pk PRIMARY KEY (id);


--
-- Name: component constr_component_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.component
    ADD CONSTRAINT constr_component_pk PRIMARY KEY (id);


--
-- Name: fed_user_required_action constr_fed_required_action; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fed_user_required_action
    ADD CONSTRAINT constr_fed_required_action PRIMARY KEY (required_action, user_id);


--
-- Name: fed_user_attribute constr_fed_user_attr_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fed_user_attribute
    ADD CONSTRAINT constr_fed_user_attr_pk PRIMARY KEY (id);


--
-- Name: fed_user_consent constr_fed_user_consent_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fed_user_consent
    ADD CONSTRAINT constr_fed_user_consent_pk PRIMARY KEY (id);


--
-- Name: fed_user_credential constr_fed_user_cred_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fed_user_credential
    ADD CONSTRAINT constr_fed_user_cred_pk PRIMARY KEY (id);


--
-- Name: fed_user_group_membership constr_fed_user_group; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fed_user_group_membership
    ADD CONSTRAINT constr_fed_user_group PRIMARY KEY (group_id, user_id);


--
-- Name: fed_user_role_mapping constr_fed_user_role; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fed_user_role_mapping
    ADD CONSTRAINT constr_fed_user_role PRIMARY KEY (role_id, user_id);


--
-- Name: federated_user constr_federated_user; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.federated_user
    ADD CONSTRAINT constr_federated_user PRIMARY KEY (id);


--
-- Name: realm_default_groups constr_realm_default_groups; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_default_groups
    ADD CONSTRAINT constr_realm_default_groups PRIMARY KEY (realm_id, group_id);


--
-- Name: realm_enabled_event_types constr_realm_enabl_event_types; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_enabled_event_types
    ADD CONSTRAINT constr_realm_enabl_event_types PRIMARY KEY (realm_id, value);


--
-- Name: realm_events_listeners constr_realm_events_listeners; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_events_listeners
    ADD CONSTRAINT constr_realm_events_listeners PRIMARY KEY (realm_id, value);


--
-- Name: realm_supported_locales constr_realm_supported_locales; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_supported_locales
    ADD CONSTRAINT constr_realm_supported_locales PRIMARY KEY (realm_id, value);


--
-- Name: identity_provider constraint_2b; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.identity_provider
    ADD CONSTRAINT constraint_2b PRIMARY KEY (internal_id);


--
-- Name: client_attributes constraint_3c; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_attributes
    ADD CONSTRAINT constraint_3c PRIMARY KEY (client_id, name);


--
-- Name: event_entity constraint_4; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.event_entity
    ADD CONSTRAINT constraint_4 PRIMARY KEY (id);


--
-- Name: federated_identity constraint_40; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.federated_identity
    ADD CONSTRAINT constraint_40 PRIMARY KEY (identity_provider, user_id);


--
-- Name: realm constraint_4a; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm
    ADD CONSTRAINT constraint_4a PRIMARY KEY (id);


--
-- Name: user_federation_provider constraint_5c; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_provider
    ADD CONSTRAINT constraint_5c PRIMARY KEY (id);


--
-- Name: client constraint_7; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client
    ADD CONSTRAINT constraint_7 PRIMARY KEY (id);


--
-- Name: scope_mapping constraint_81; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.scope_mapping
    ADD CONSTRAINT constraint_81 PRIMARY KEY (client_id, role_id);


--
-- Name: client_node_registrations constraint_84; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_node_registrations
    ADD CONSTRAINT constraint_84 PRIMARY KEY (client_id, name);


--
-- Name: realm_attribute constraint_9; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_attribute
    ADD CONSTRAINT constraint_9 PRIMARY KEY (name, realm_id);


--
-- Name: realm_required_credential constraint_92; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_required_credential
    ADD CONSTRAINT constraint_92 PRIMARY KEY (realm_id, type);


--
-- Name: keycloak_role constraint_a; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keycloak_role
    ADD CONSTRAINT constraint_a PRIMARY KEY (id);


--
-- Name: admin_event_entity constraint_admin_event_entity; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.admin_event_entity
    ADD CONSTRAINT constraint_admin_event_entity PRIMARY KEY (id);


--
-- Name: authenticator_config_entry constraint_auth_cfg_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.authenticator_config_entry
    ADD CONSTRAINT constraint_auth_cfg_pk PRIMARY KEY (authenticator_id, name);


--
-- Name: authentication_execution constraint_auth_exec_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.authentication_execution
    ADD CONSTRAINT constraint_auth_exec_pk PRIMARY KEY (id);


--
-- Name: authentication_flow constraint_auth_flow_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.authentication_flow
    ADD CONSTRAINT constraint_auth_flow_pk PRIMARY KEY (id);


--
-- Name: authenticator_config constraint_auth_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.authenticator_config
    ADD CONSTRAINT constraint_auth_pk PRIMARY KEY (id);


--
-- Name: user_role_mapping constraint_c; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_role_mapping
    ADD CONSTRAINT constraint_c PRIMARY KEY (role_id, user_id);


--
-- Name: composite_role constraint_composite_role; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.composite_role
    ADD CONSTRAINT constraint_composite_role PRIMARY KEY (composite, child_role);


--
-- Name: identity_provider_config constraint_d; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.identity_provider_config
    ADD CONSTRAINT constraint_d PRIMARY KEY (identity_provider_id, name);


--
-- Name: policy_config constraint_dpc; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.policy_config
    ADD CONSTRAINT constraint_dpc PRIMARY KEY (policy_id, name);


--
-- Name: realm_smtp_config constraint_e; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_smtp_config
    ADD CONSTRAINT constraint_e PRIMARY KEY (realm_id, name);


--
-- Name: credential constraint_f; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.credential
    ADD CONSTRAINT constraint_f PRIMARY KEY (id);


--
-- Name: user_federation_config constraint_f9; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_config
    ADD CONSTRAINT constraint_f9 PRIMARY KEY (user_federation_provider_id, name);


--
-- Name: resource_server_perm_ticket constraint_fapmt; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_perm_ticket
    ADD CONSTRAINT constraint_fapmt PRIMARY KEY (id);


--
-- Name: resource_server_resource constraint_farsr; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_resource
    ADD CONSTRAINT constraint_farsr PRIMARY KEY (id);


--
-- Name: resource_server_policy constraint_farsrp; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_policy
    ADD CONSTRAINT constraint_farsrp PRIMARY KEY (id);


--
-- Name: associated_policy constraint_farsrpap; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.associated_policy
    ADD CONSTRAINT constraint_farsrpap PRIMARY KEY (policy_id, associated_policy_id);


--
-- Name: resource_policy constraint_farsrpp; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_policy
    ADD CONSTRAINT constraint_farsrpp PRIMARY KEY (resource_id, policy_id);


--
-- Name: resource_server_scope constraint_farsrs; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_scope
    ADD CONSTRAINT constraint_farsrs PRIMARY KEY (id);


--
-- Name: resource_scope constraint_farsrsp; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_scope
    ADD CONSTRAINT constraint_farsrsp PRIMARY KEY (resource_id, scope_id);


--
-- Name: scope_policy constraint_farsrsps; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.scope_policy
    ADD CONSTRAINT constraint_farsrsps PRIMARY KEY (scope_id, policy_id);


--
-- Name: user_entity constraint_fb; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_entity
    ADD CONSTRAINT constraint_fb PRIMARY KEY (id);


--
-- Name: user_federation_mapper_config constraint_fedmapper_cfg_pm; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_mapper_config
    ADD CONSTRAINT constraint_fedmapper_cfg_pm PRIMARY KEY (user_federation_mapper_id, name);


--
-- Name: user_federation_mapper constraint_fedmapperpm; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_mapper
    ADD CONSTRAINT constraint_fedmapperpm PRIMARY KEY (id);


--
-- Name: fed_user_consent_cl_scope constraint_fgrntcsnt_clsc_pm; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.fed_user_consent_cl_scope
    ADD CONSTRAINT constraint_fgrntcsnt_clsc_pm PRIMARY KEY (user_consent_id, scope_id);


--
-- Name: user_consent_client_scope constraint_grntcsnt_clsc_pm; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_consent_client_scope
    ADD CONSTRAINT constraint_grntcsnt_clsc_pm PRIMARY KEY (user_consent_id, scope_id);


--
-- Name: user_consent constraint_grntcsnt_pm; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_consent
    ADD CONSTRAINT constraint_grntcsnt_pm PRIMARY KEY (id);


--
-- Name: keycloak_group constraint_group; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keycloak_group
    ADD CONSTRAINT constraint_group PRIMARY KEY (id);


--
-- Name: group_attribute constraint_group_attribute_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_attribute
    ADD CONSTRAINT constraint_group_attribute_pk PRIMARY KEY (id);


--
-- Name: group_role_mapping constraint_group_role; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_role_mapping
    ADD CONSTRAINT constraint_group_role PRIMARY KEY (role_id, group_id);


--
-- Name: identity_provider_mapper constraint_idpm; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.identity_provider_mapper
    ADD CONSTRAINT constraint_idpm PRIMARY KEY (id);


--
-- Name: idp_mapper_config constraint_idpmconfig; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.idp_mapper_config
    ADD CONSTRAINT constraint_idpmconfig PRIMARY KEY (idp_mapper_id, name);


--
-- Name: jgroups_ping constraint_jgroups_ping; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.jgroups_ping
    ADD CONSTRAINT constraint_jgroups_ping PRIMARY KEY (address);


--
-- Name: migration_model constraint_migmod; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.migration_model
    ADD CONSTRAINT constraint_migmod PRIMARY KEY (id);


--
-- Name: offline_client_session constraint_offl_cl_ses_pk3; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.offline_client_session
    ADD CONSTRAINT constraint_offl_cl_ses_pk3 PRIMARY KEY (user_session_id, client_id, client_storage_provider, external_client_id, offline_flag);


--
-- Name: offline_user_session constraint_offl_us_ses_pk2; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.offline_user_session
    ADD CONSTRAINT constraint_offl_us_ses_pk2 PRIMARY KEY (user_session_id, offline_flag);


--
-- Name: org_invitation constraint_org_invitation; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.org_invitation
    ADD CONSTRAINT constraint_org_invitation PRIMARY KEY (id);


--
-- Name: protocol_mapper constraint_pcm; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.protocol_mapper
    ADD CONSTRAINT constraint_pcm PRIMARY KEY (id);


--
-- Name: protocol_mapper_config constraint_pmconfig; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.protocol_mapper_config
    ADD CONSTRAINT constraint_pmconfig PRIMARY KEY (protocol_mapper_id, name);


--
-- Name: redirect_uris constraint_redirect_uris; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.redirect_uris
    ADD CONSTRAINT constraint_redirect_uris PRIMARY KEY (client_id, value);


--
-- Name: required_action_config constraint_req_act_cfg_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.required_action_config
    ADD CONSTRAINT constraint_req_act_cfg_pk PRIMARY KEY (required_action_id, name);


--
-- Name: required_action_provider constraint_req_act_prv_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.required_action_provider
    ADD CONSTRAINT constraint_req_act_prv_pk PRIMARY KEY (id);


--
-- Name: user_required_action constraint_required_action; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_required_action
    ADD CONSTRAINT constraint_required_action PRIMARY KEY (required_action, user_id);


--
-- Name: resource_uris constraint_resour_uris_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_uris
    ADD CONSTRAINT constraint_resour_uris_pk PRIMARY KEY (resource_id, value);


--
-- Name: role_attribute constraint_role_attribute_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.role_attribute
    ADD CONSTRAINT constraint_role_attribute_pk PRIMARY KEY (id);


--
-- Name: revoked_token constraint_rt; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.revoked_token
    ADD CONSTRAINT constraint_rt PRIMARY KEY (id);


--
-- Name: user_attribute constraint_user_attribute_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_attribute
    ADD CONSTRAINT constraint_user_attribute_pk PRIMARY KEY (id);


--
-- Name: user_group_membership constraint_user_group; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_group_membership
    ADD CONSTRAINT constraint_user_group PRIMARY KEY (group_id, user_id);


--
-- Name: web_origins constraint_web_origins; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.web_origins
    ADD CONSTRAINT constraint_web_origins PRIMARY KEY (client_id, value);


--
-- Name: databasechangeloglock databasechangeloglock_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.databasechangeloglock
    ADD CONSTRAINT databasechangeloglock_pkey PRIMARY KEY (id);


--
-- Name: client_scope_attributes pk_cl_tmpl_attr; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_scope_attributes
    ADD CONSTRAINT pk_cl_tmpl_attr PRIMARY KEY (scope_id, name);


--
-- Name: client_scope pk_cli_template; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_scope
    ADD CONSTRAINT pk_cli_template PRIMARY KEY (id);


--
-- Name: radius_dm_client_end_session pk_radius_c_dm_end_session; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.radius_dm_client_end_session
    ADD CONSTRAINT pk_radius_c_dm_end_session PRIMARY KEY (session_id);


--
-- Name: radius_dm_keycloak_end_session pk_radius_dm_end_session; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.radius_dm_keycloak_end_session
    ADD CONSTRAINT pk_radius_dm_end_session PRIMARY KEY (session_id);


--
-- Name: radius_dm_session pk_radius_dm_session; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.radius_dm_session
    ADD CONSTRAINT pk_radius_dm_session PRIMARY KEY (session_id);


--
-- Name: resource_server pk_resource_server; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server
    ADD CONSTRAINT pk_resource_server PRIMARY KEY (id);


--
-- Name: client_scope_role_mapping pk_template_scope; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_scope_role_mapping
    ADD CONSTRAINT pk_template_scope PRIMARY KEY (scope_id, role_id);


--
-- Name: workflow_state pk_workflow_state; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workflow_state
    ADD CONSTRAINT pk_workflow_state PRIMARY KEY (execution_id);


--
-- Name: default_client_scope r_def_cli_scope_bind; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.default_client_scope
    ADD CONSTRAINT r_def_cli_scope_bind PRIMARY KEY (realm_id, scope_id);


--
-- Name: realm_localizations realm_localizations_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_localizations
    ADD CONSTRAINT realm_localizations_pkey PRIMARY KEY (realm_id, locale);


--
-- Name: resource_attribute res_attr_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_attribute
    ADD CONSTRAINT res_attr_pk PRIMARY KEY (id);


--
-- Name: keycloak_group sibling_names; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keycloak_group
    ADD CONSTRAINT sibling_names UNIQUE (realm_id, parent_group, name);


--
-- Name: identity_provider uk_2daelwnibji49avxsrtuf6xj33; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.identity_provider
    ADD CONSTRAINT uk_2daelwnibji49avxsrtuf6xj33 UNIQUE (provider_alias, realm_id);


--
-- Name: client uk_b71cjlbenv945rb6gcon438at; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client
    ADD CONSTRAINT uk_b71cjlbenv945rb6gcon438at UNIQUE (realm_id, client_id);


--
-- Name: client_scope uk_cli_scope; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_scope
    ADD CONSTRAINT uk_cli_scope UNIQUE (realm_id, name);


--
-- Name: user_entity uk_dykn684sl8up1crfei6eckhd7; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_entity
    ADD CONSTRAINT uk_dykn684sl8up1crfei6eckhd7 UNIQUE (realm_id, email_constraint);


--
-- Name: user_consent uk_external_consent; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_consent
    ADD CONSTRAINT uk_external_consent UNIQUE (client_storage_provider, external_client_id, user_id);


--
-- Name: resource_server_resource uk_frsr6t700s9v50bu18ws5ha6; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_resource
    ADD CONSTRAINT uk_frsr6t700s9v50bu18ws5ha6 UNIQUE (name, owner, resource_server_id);


--
-- Name: resource_server_perm_ticket uk_frsr6t700s9v50bu18ws5pmt; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_perm_ticket
    ADD CONSTRAINT uk_frsr6t700s9v50bu18ws5pmt UNIQUE (owner, requester, resource_server_id, resource_id, scope_id);


--
-- Name: resource_server_policy uk_frsrpt700s9v50bu18ws5ha6; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_policy
    ADD CONSTRAINT uk_frsrpt700s9v50bu18ws5ha6 UNIQUE (name, resource_server_id);


--
-- Name: resource_server_scope uk_frsrst700s9v50bu18ws5ha6; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_scope
    ADD CONSTRAINT uk_frsrst700s9v50bu18ws5ha6 UNIQUE (name, resource_server_id);


--
-- Name: user_consent uk_local_consent; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_consent
    ADD CONSTRAINT uk_local_consent UNIQUE (client_id, user_id);


--
-- Name: migration_model uk_migration_update_time; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.migration_model
    ADD CONSTRAINT uk_migration_update_time UNIQUE (update_time);


--
-- Name: migration_model uk_migration_version; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.migration_model
    ADD CONSTRAINT uk_migration_version UNIQUE (version);


--
-- Name: org uk_org_alias; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.org
    ADD CONSTRAINT uk_org_alias UNIQUE (realm_id, alias);


--
-- Name: org uk_org_group; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.org
    ADD CONSTRAINT uk_org_group UNIQUE (group_id);


--
-- Name: org_invitation uk_org_invitation_email; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.org_invitation
    ADD CONSTRAINT uk_org_invitation_email UNIQUE (organization_id, email);


--
-- Name: org uk_org_name; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.org
    ADD CONSTRAINT uk_org_name UNIQUE (realm_id, name);


--
-- Name: realm uk_orvsdmla56612eaefiq6wl5oi; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm
    ADD CONSTRAINT uk_orvsdmla56612eaefiq6wl5oi UNIQUE (name);


--
-- Name: user_entity uk_ru8tt6t700s9v50bu18ws5ha6; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_entity
    ADD CONSTRAINT uk_ru8tt6t700s9v50bu18ws5ha6 UNIQUE (realm_id, username);


--
-- Name: workflow_state uq_workflow_resource; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.workflow_state
    ADD CONSTRAINT uq_workflow_resource UNIQUE (workflow_id, resource_id);


--
-- Name: fed_user_attr_long_values; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fed_user_attr_long_values ON public.fed_user_attribute USING btree (long_value_hash, name);


--
-- Name: fed_user_attr_long_values_lower_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX fed_user_attr_long_values_lower_case ON public.fed_user_attribute USING btree (long_value_hash_lower_case, name);


--
-- Name: idx_admin_event_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_admin_event_time ON public.admin_event_entity USING btree (realm_id, admin_event_time);


--
-- Name: idx_assoc_pol_assoc_pol_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_assoc_pol_assoc_pol_id ON public.associated_policy USING btree (associated_policy_id);


--
-- Name: idx_auth_config_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_config_realm ON public.authenticator_config USING btree (realm_id);


--
-- Name: idx_auth_exec_flow; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_exec_flow ON public.authentication_execution USING btree (flow_id);


--
-- Name: idx_auth_exec_realm_flow; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_exec_realm_flow ON public.authentication_execution USING btree (realm_id, flow_id);


--
-- Name: idx_auth_flow_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_auth_flow_realm ON public.authentication_flow USING btree (realm_id);


--
-- Name: idx_broker_link_identity_provider; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_broker_link_identity_provider ON public.broker_link USING btree (realm_id, identity_provider, broker_user_id);


--
-- Name: idx_broker_link_user_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_broker_link_user_id ON public.broker_link USING btree (user_id);


--
-- Name: idx_cl_clscope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_cl_clscope ON public.client_scope_client USING btree (scope_id);


--
-- Name: idx_client_att_by_name_value; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_client_att_by_name_value ON public.client_attributes USING btree (name, substr(value, 1, 255));


--
-- Name: idx_client_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_client_id ON public.client USING btree (client_id);


--
-- Name: idx_client_init_acc_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_client_init_acc_realm ON public.client_initial_access USING btree (realm_id);


--
-- Name: idx_clscope_attrs; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_clscope_attrs ON public.client_scope_attributes USING btree (scope_id);


--
-- Name: idx_clscope_cl; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_clscope_cl ON public.client_scope_client USING btree (client_id);


--
-- Name: idx_clscope_protmap; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_clscope_protmap ON public.protocol_mapper USING btree (client_scope_id);


--
-- Name: idx_clscope_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_clscope_role ON public.client_scope_role_mapping USING btree (scope_id);


--
-- Name: idx_compo_config_compo; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_compo_config_compo ON public.component_config USING btree (component_id);


--
-- Name: idx_component_provider_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_component_provider_type ON public.component USING btree (provider_type);


--
-- Name: idx_component_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_component_realm ON public.component USING btree (realm_id);


--
-- Name: idx_composite; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_composite ON public.composite_role USING btree (composite);


--
-- Name: idx_composite_child; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_composite_child ON public.composite_role USING btree (child_role);


--
-- Name: idx_defcls_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_defcls_realm ON public.default_client_scope USING btree (realm_id);


--
-- Name: idx_defcls_scope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_defcls_scope ON public.default_client_scope USING btree (scope_id);


--
-- Name: idx_event_entity_user_id_type; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_event_entity_user_id_type ON public.event_entity USING btree (user_id, type, event_time);


--
-- Name: idx_event_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_event_time ON public.event_entity USING btree (realm_id, event_time);


--
-- Name: idx_fedidentity_feduser; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fedidentity_feduser ON public.federated_identity USING btree (federated_user_id);


--
-- Name: idx_fedidentity_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fedidentity_user ON public.federated_identity USING btree (user_id);


--
-- Name: idx_fu_attribute; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_attribute ON public.fed_user_attribute USING btree (user_id, realm_id, name);


--
-- Name: idx_fu_cnsnt_ext; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_cnsnt_ext ON public.fed_user_consent USING btree (user_id, client_storage_provider, external_client_id);


--
-- Name: idx_fu_consent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_consent ON public.fed_user_consent USING btree (user_id, client_id);


--
-- Name: idx_fu_consent_ru; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_consent_ru ON public.fed_user_consent USING btree (realm_id, user_id);


--
-- Name: idx_fu_credential; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_credential ON public.fed_user_credential USING btree (user_id, type);


--
-- Name: idx_fu_credential_ru; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_credential_ru ON public.fed_user_credential USING btree (realm_id, user_id);


--
-- Name: idx_fu_group_membership; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_group_membership ON public.fed_user_group_membership USING btree (user_id, group_id);


--
-- Name: idx_fu_group_membership_ru; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_group_membership_ru ON public.fed_user_group_membership USING btree (realm_id, user_id);


--
-- Name: idx_fu_required_action; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_required_action ON public.fed_user_required_action USING btree (user_id, required_action);


--
-- Name: idx_fu_required_action_ru; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_required_action_ru ON public.fed_user_required_action USING btree (realm_id, user_id);


--
-- Name: idx_fu_role_mapping; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_role_mapping ON public.fed_user_role_mapping USING btree (user_id, role_id);


--
-- Name: idx_fu_role_mapping_ru; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_fu_role_mapping_ru ON public.fed_user_role_mapping USING btree (realm_id, user_id);


--
-- Name: idx_group_att_by_name_value; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_group_att_by_name_value ON public.group_attribute USING btree (name, ((value)::character varying(250)));


--
-- Name: idx_group_attr_group; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_group_attr_group ON public.group_attribute USING btree (group_id);


--
-- Name: idx_group_role_mapp_group; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_group_role_mapp_group ON public.group_role_mapping USING btree (group_id);


--
-- Name: idx_id_prov_mapp_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_id_prov_mapp_realm ON public.identity_provider_mapper USING btree (realm_id);


--
-- Name: idx_ident_prov_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_ident_prov_realm ON public.identity_provider USING btree (realm_id);


--
-- Name: idx_idp_for_login; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_idp_for_login ON public.identity_provider USING btree (realm_id, enabled, link_only, hide_on_login, organization_id);


--
-- Name: idx_idp_realm_org; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_idp_realm_org ON public.identity_provider USING btree (realm_id, organization_id);


--
-- Name: idx_keycloak_role_client; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_keycloak_role_client ON public.keycloak_role USING btree (client);


--
-- Name: idx_keycloak_role_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_keycloak_role_realm ON public.keycloak_role USING btree (realm);


--
-- Name: idx_offline_css_by_client; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_offline_css_by_client ON public.offline_client_session USING btree (client_id, offline_flag) WHERE ((client_id)::text <> 'external'::text);


--
-- Name: idx_offline_css_by_client_storage_provider; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_offline_css_by_client_storage_provider ON public.offline_client_session USING btree (client_storage_provider, external_client_id, offline_flag) WHERE ((client_storage_provider)::text <> 'internal'::text);


--
-- Name: idx_offline_uss_by_broker_session_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_offline_uss_by_broker_session_id ON public.offline_user_session USING btree (broker_session_id, realm_id);


--
-- Name: idx_offline_uss_by_user; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_offline_uss_by_user ON public.offline_user_session USING btree (user_id, realm_id, offline_flag);


--
-- Name: idx_org_domain_org_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_org_domain_org_id ON public.org_domain USING btree (org_id);


--
-- Name: idx_org_invitation_email; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_org_invitation_email ON public.org_invitation USING btree (email);


--
-- Name: idx_org_invitation_expires; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_org_invitation_expires ON public.org_invitation USING btree (expires_at);


--
-- Name: idx_org_invitation_org_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_org_invitation_org_id ON public.org_invitation USING btree (organization_id);


--
-- Name: idx_perm_ticket_owner; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_perm_ticket_owner ON public.resource_server_perm_ticket USING btree (owner);


--
-- Name: idx_perm_ticket_requester; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_perm_ticket_requester ON public.resource_server_perm_ticket USING btree (requester);


--
-- Name: idx_protocol_mapper_client; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_protocol_mapper_client ON public.protocol_mapper USING btree (client_id);


--
-- Name: idx_realm_attr_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_realm_attr_realm ON public.realm_attribute USING btree (realm_id);


--
-- Name: idx_realm_clscope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_realm_clscope ON public.client_scope USING btree (realm_id);


--
-- Name: idx_realm_def_grp_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_realm_def_grp_realm ON public.realm_default_groups USING btree (realm_id);


--
-- Name: idx_realm_evt_list_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_realm_evt_list_realm ON public.realm_events_listeners USING btree (realm_id);


--
-- Name: idx_realm_evt_types_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_realm_evt_types_realm ON public.realm_enabled_event_types USING btree (realm_id);


--
-- Name: idx_realm_master_adm_cli; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_realm_master_adm_cli ON public.realm USING btree (master_admin_client);


--
-- Name: idx_realm_supp_local_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_realm_supp_local_realm ON public.realm_supported_locales USING btree (realm_id);


--
-- Name: idx_redir_uri_client; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_redir_uri_client ON public.redirect_uris USING btree (client_id);


--
-- Name: idx_req_act_prov_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_req_act_prov_realm ON public.required_action_provider USING btree (realm_id);


--
-- Name: idx_res_policy_policy; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_res_policy_policy ON public.resource_policy USING btree (policy_id);


--
-- Name: idx_res_scope_scope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_res_scope_scope ON public.resource_scope USING btree (scope_id);


--
-- Name: idx_res_serv_pol_res_serv; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_res_serv_pol_res_serv ON public.resource_server_policy USING btree (resource_server_id);


--
-- Name: idx_res_srv_res_res_srv; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_res_srv_res_res_srv ON public.resource_server_resource USING btree (resource_server_id);


--
-- Name: idx_res_srv_scope_res_srv; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_res_srv_scope_res_srv ON public.resource_server_scope USING btree (resource_server_id);


--
-- Name: idx_rev_token_on_expire; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_rev_token_on_expire ON public.revoked_token USING btree (expire);


--
-- Name: idx_role_attribute; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_role_attribute ON public.role_attribute USING btree (role_id);


--
-- Name: idx_role_clscope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_role_clscope ON public.client_scope_role_mapping USING btree (role_id);


--
-- Name: idx_scope_mapping_role; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_scope_mapping_role ON public.scope_mapping USING btree (role_id);


--
-- Name: idx_scope_policy_policy; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_scope_policy_policy ON public.scope_policy USING btree (policy_id);


--
-- Name: idx_update_time; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_update_time ON public.migration_model USING btree (update_time);


--
-- Name: idx_usconsent_clscope; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_usconsent_clscope ON public.user_consent_client_scope USING btree (user_consent_id);


--
-- Name: idx_usconsent_scope_id; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_usconsent_scope_id ON public.user_consent_client_scope USING btree (scope_id);


--
-- Name: idx_user_attribute; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_attribute ON public.user_attribute USING btree (user_id);


--
-- Name: idx_user_attribute_name; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_attribute_name ON public.user_attribute USING btree (name, value);


--
-- Name: idx_user_consent; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_consent ON public.user_consent USING btree (user_id);


--
-- Name: idx_user_credential; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_credential ON public.credential USING btree (user_id);


--
-- Name: idx_user_email; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_email ON public.user_entity USING btree (email);


--
-- Name: idx_user_group_mapping; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_group_mapping ON public.user_group_membership USING btree (user_id);


--
-- Name: idx_user_reqactions; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_reqactions ON public.user_required_action USING btree (user_id);


--
-- Name: idx_user_role_mapping; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_role_mapping ON public.user_role_mapping USING btree (user_id);


--
-- Name: idx_user_service_account; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_service_account ON public.user_entity USING btree (realm_id, service_account_client_link);


--
-- Name: idx_user_session_expiration_created; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_session_expiration_created ON public.offline_user_session USING btree (realm_id, offline_flag, remember_me, created_on, user_session_id, user_id);


--
-- Name: idx_user_session_expiration_last_refresh; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_user_session_expiration_last_refresh ON public.offline_user_session USING btree (realm_id, offline_flag, remember_me, last_session_refresh, user_session_id, user_id);


--
-- Name: idx_usr_fed_map_fed_prv; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_usr_fed_map_fed_prv ON public.user_federation_mapper USING btree (federation_provider_id);


--
-- Name: idx_usr_fed_map_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_usr_fed_map_realm ON public.user_federation_mapper USING btree (realm_id);


--
-- Name: idx_usr_fed_prv_realm; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_usr_fed_prv_realm ON public.user_federation_provider USING btree (realm_id);


--
-- Name: idx_web_orig_client; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_web_orig_client ON public.web_origins USING btree (client_id);


--
-- Name: idx_workflow_state_provider; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_workflow_state_provider ON public.workflow_state USING btree (resource_id);


--
-- Name: idx_workflow_state_step; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX idx_workflow_state_step ON public.workflow_state USING btree (workflow_id, scheduled_step_id);


--
-- Name: user_attr_long_values; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX user_attr_long_values ON public.user_attribute USING btree (long_value_hash, name);


--
-- Name: user_attr_long_values_lower_case; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX user_attr_long_values_lower_case ON public.user_attribute USING btree (long_value_hash_lower_case, name);


--
-- Name: identity_provider fk2b4ebc52ae5c3b34; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.identity_provider
    ADD CONSTRAINT fk2b4ebc52ae5c3b34 FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: client_attributes fk3c47c64beacca966; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_attributes
    ADD CONSTRAINT fk3c47c64beacca966 FOREIGN KEY (client_id) REFERENCES public.client(id);


--
-- Name: federated_identity fk404288b92ef007a6; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.federated_identity
    ADD CONSTRAINT fk404288b92ef007a6 FOREIGN KEY (user_id) REFERENCES public.user_entity(id);


--
-- Name: client_node_registrations fk4129723ba992f594; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_node_registrations
    ADD CONSTRAINT fk4129723ba992f594 FOREIGN KEY (client_id) REFERENCES public.client(id);


--
-- Name: redirect_uris fk_1burs8pb4ouj97h5wuppahv9f; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.redirect_uris
    ADD CONSTRAINT fk_1burs8pb4ouj97h5wuppahv9f FOREIGN KEY (client_id) REFERENCES public.client(id);


--
-- Name: user_federation_provider fk_1fj32f6ptolw2qy60cd8n01e8; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_provider
    ADD CONSTRAINT fk_1fj32f6ptolw2qy60cd8n01e8 FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: realm_required_credential fk_5hg65lybevavkqfki3kponh9v; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_required_credential
    ADD CONSTRAINT fk_5hg65lybevavkqfki3kponh9v FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: resource_attribute fk_5hrm2vlf9ql5fu022kqepovbr; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_attribute
    ADD CONSTRAINT fk_5hrm2vlf9ql5fu022kqepovbr FOREIGN KEY (resource_id) REFERENCES public.resource_server_resource(id);


--
-- Name: user_attribute fk_5hrm2vlf9ql5fu043kqepovbr; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_attribute
    ADD CONSTRAINT fk_5hrm2vlf9ql5fu043kqepovbr FOREIGN KEY (user_id) REFERENCES public.user_entity(id);


--
-- Name: user_required_action fk_6qj3w1jw9cvafhe19bwsiuvmd; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_required_action
    ADD CONSTRAINT fk_6qj3w1jw9cvafhe19bwsiuvmd FOREIGN KEY (user_id) REFERENCES public.user_entity(id);


--
-- Name: keycloak_role fk_6vyqfe4cn4wlq8r6kt5vdsj5c; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.keycloak_role
    ADD CONSTRAINT fk_6vyqfe4cn4wlq8r6kt5vdsj5c FOREIGN KEY (realm) REFERENCES public.realm(id);


--
-- Name: realm_smtp_config fk_70ej8xdxgxd0b9hh6180irr0o; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_smtp_config
    ADD CONSTRAINT fk_70ej8xdxgxd0b9hh6180irr0o FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: realm_attribute fk_8shxd6l3e9atqukacxgpffptw; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_attribute
    ADD CONSTRAINT fk_8shxd6l3e9atqukacxgpffptw FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: composite_role fk_a63wvekftu8jo1pnj81e7mce2; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.composite_role
    ADD CONSTRAINT fk_a63wvekftu8jo1pnj81e7mce2 FOREIGN KEY (composite) REFERENCES public.keycloak_role(id);


--
-- Name: authentication_execution fk_auth_exec_flow; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.authentication_execution
    ADD CONSTRAINT fk_auth_exec_flow FOREIGN KEY (flow_id) REFERENCES public.authentication_flow(id);


--
-- Name: authentication_execution fk_auth_exec_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.authentication_execution
    ADD CONSTRAINT fk_auth_exec_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: authentication_flow fk_auth_flow_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.authentication_flow
    ADD CONSTRAINT fk_auth_flow_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: authenticator_config fk_auth_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.authenticator_config
    ADD CONSTRAINT fk_auth_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: user_role_mapping fk_c4fqv34p1mbylloxang7b1q3l; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_role_mapping
    ADD CONSTRAINT fk_c4fqv34p1mbylloxang7b1q3l FOREIGN KEY (user_id) REFERENCES public.user_entity(id);


--
-- Name: client_scope_attributes fk_cl_scope_attr_scope; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_scope_attributes
    ADD CONSTRAINT fk_cl_scope_attr_scope FOREIGN KEY (scope_id) REFERENCES public.client_scope(id);


--
-- Name: client_scope_role_mapping fk_cl_scope_rm_scope; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_scope_role_mapping
    ADD CONSTRAINT fk_cl_scope_rm_scope FOREIGN KEY (scope_id) REFERENCES public.client_scope(id);


--
-- Name: protocol_mapper fk_cli_scope_mapper; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.protocol_mapper
    ADD CONSTRAINT fk_cli_scope_mapper FOREIGN KEY (client_scope_id) REFERENCES public.client_scope(id);


--
-- Name: client_initial_access fk_client_init_acc_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.client_initial_access
    ADD CONSTRAINT fk_client_init_acc_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: component_config fk_component_config; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.component_config
    ADD CONSTRAINT fk_component_config FOREIGN KEY (component_id) REFERENCES public.component(id);


--
-- Name: component fk_component_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.component
    ADD CONSTRAINT fk_component_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: realm_default_groups fk_def_groups_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_default_groups
    ADD CONSTRAINT fk_def_groups_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: radius_dm_session fk_dm_client_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.radius_dm_session
    ADD CONSTRAINT fk_dm_client_user FOREIGN KEY (client_id) REFERENCES public.client(id) ON DELETE CASCADE;


--
-- Name: radius_dm_client_end_session fk_dm_e_session_id; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.radius_dm_client_end_session
    ADD CONSTRAINT fk_dm_e_session_id FOREIGN KEY (session_id) REFERENCES public.radius_dm_session(session_id) ON DELETE CASCADE;


--
-- Name: radius_dm_keycloak_end_session fk_dm_k_session_id; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.radius_dm_keycloak_end_session
    ADD CONSTRAINT fk_dm_k_session_id FOREIGN KEY (session_id) REFERENCES public.radius_dm_session(session_id) ON DELETE CASCADE;


--
-- Name: radius_dm_session fk_dm_session_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.radius_dm_session
    ADD CONSTRAINT fk_dm_session_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id) ON DELETE CASCADE;


--
-- Name: radius_dm_session fk_dm_session_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.radius_dm_session
    ADD CONSTRAINT fk_dm_session_user FOREIGN KEY (user_id) REFERENCES public.user_entity(id) ON DELETE CASCADE;


--
-- Name: user_federation_mapper_config fk_fedmapper_cfg; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_mapper_config
    ADD CONSTRAINT fk_fedmapper_cfg FOREIGN KEY (user_federation_mapper_id) REFERENCES public.user_federation_mapper(id);


--
-- Name: user_federation_mapper fk_fedmapperpm_fedprv; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_mapper
    ADD CONSTRAINT fk_fedmapperpm_fedprv FOREIGN KEY (federation_provider_id) REFERENCES public.user_federation_provider(id);


--
-- Name: user_federation_mapper fk_fedmapperpm_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_mapper
    ADD CONSTRAINT fk_fedmapperpm_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: associated_policy fk_frsr5s213xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.associated_policy
    ADD CONSTRAINT fk_frsr5s213xcx4wnkog82ssrfy FOREIGN KEY (associated_policy_id) REFERENCES public.resource_server_policy(id);


--
-- Name: scope_policy fk_frsrasp13xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.scope_policy
    ADD CONSTRAINT fk_frsrasp13xcx4wnkog82ssrfy FOREIGN KEY (policy_id) REFERENCES public.resource_server_policy(id);


--
-- Name: resource_server_perm_ticket fk_frsrho213xcx4wnkog82sspmt; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_perm_ticket
    ADD CONSTRAINT fk_frsrho213xcx4wnkog82sspmt FOREIGN KEY (resource_server_id) REFERENCES public.resource_server(id);


--
-- Name: resource_server_resource fk_frsrho213xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_resource
    ADD CONSTRAINT fk_frsrho213xcx4wnkog82ssrfy FOREIGN KEY (resource_server_id) REFERENCES public.resource_server(id);


--
-- Name: resource_server_perm_ticket fk_frsrho213xcx4wnkog83sspmt; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_perm_ticket
    ADD CONSTRAINT fk_frsrho213xcx4wnkog83sspmt FOREIGN KEY (resource_id) REFERENCES public.resource_server_resource(id);


--
-- Name: resource_server_perm_ticket fk_frsrho213xcx4wnkog84sspmt; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_perm_ticket
    ADD CONSTRAINT fk_frsrho213xcx4wnkog84sspmt FOREIGN KEY (scope_id) REFERENCES public.resource_server_scope(id);


--
-- Name: associated_policy fk_frsrpas14xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.associated_policy
    ADD CONSTRAINT fk_frsrpas14xcx4wnkog82ssrfy FOREIGN KEY (policy_id) REFERENCES public.resource_server_policy(id);


--
-- Name: scope_policy fk_frsrpass3xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.scope_policy
    ADD CONSTRAINT fk_frsrpass3xcx4wnkog82ssrfy FOREIGN KEY (scope_id) REFERENCES public.resource_server_scope(id);


--
-- Name: resource_server_perm_ticket fk_frsrpo2128cx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_perm_ticket
    ADD CONSTRAINT fk_frsrpo2128cx4wnkog82ssrfy FOREIGN KEY (policy_id) REFERENCES public.resource_server_policy(id);


--
-- Name: resource_server_policy fk_frsrpo213xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_policy
    ADD CONSTRAINT fk_frsrpo213xcx4wnkog82ssrfy FOREIGN KEY (resource_server_id) REFERENCES public.resource_server(id);


--
-- Name: resource_scope fk_frsrpos13xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_scope
    ADD CONSTRAINT fk_frsrpos13xcx4wnkog82ssrfy FOREIGN KEY (resource_id) REFERENCES public.resource_server_resource(id);


--
-- Name: resource_policy fk_frsrpos53xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_policy
    ADD CONSTRAINT fk_frsrpos53xcx4wnkog82ssrfy FOREIGN KEY (resource_id) REFERENCES public.resource_server_resource(id);


--
-- Name: resource_policy fk_frsrpp213xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_policy
    ADD CONSTRAINT fk_frsrpp213xcx4wnkog82ssrfy FOREIGN KEY (policy_id) REFERENCES public.resource_server_policy(id);


--
-- Name: resource_scope fk_frsrps213xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_scope
    ADD CONSTRAINT fk_frsrps213xcx4wnkog82ssrfy FOREIGN KEY (scope_id) REFERENCES public.resource_server_scope(id);


--
-- Name: resource_server_scope fk_frsrso213xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_server_scope
    ADD CONSTRAINT fk_frsrso213xcx4wnkog82ssrfy FOREIGN KEY (resource_server_id) REFERENCES public.resource_server(id);


--
-- Name: composite_role fk_gr7thllb9lu8q4vqa4524jjy8; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.composite_role
    ADD CONSTRAINT fk_gr7thllb9lu8q4vqa4524jjy8 FOREIGN KEY (child_role) REFERENCES public.keycloak_role(id);


--
-- Name: user_consent_client_scope fk_grntcsnt_clsc_usc; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_consent_client_scope
    ADD CONSTRAINT fk_grntcsnt_clsc_usc FOREIGN KEY (user_consent_id) REFERENCES public.user_consent(id);


--
-- Name: user_consent fk_grntcsnt_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_consent
    ADD CONSTRAINT fk_grntcsnt_user FOREIGN KEY (user_id) REFERENCES public.user_entity(id);


--
-- Name: group_attribute fk_group_attribute_group; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_attribute
    ADD CONSTRAINT fk_group_attribute_group FOREIGN KEY (group_id) REFERENCES public.keycloak_group(id);


--
-- Name: group_role_mapping fk_group_role_group; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.group_role_mapping
    ADD CONSTRAINT fk_group_role_group FOREIGN KEY (group_id) REFERENCES public.keycloak_group(id);


--
-- Name: realm_enabled_event_types fk_h846o4h0w8epx5nwedrf5y69j; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_enabled_event_types
    ADD CONSTRAINT fk_h846o4h0w8epx5nwedrf5y69j FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: realm_events_listeners fk_h846o4h0w8epx5nxev9f5y69j; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_events_listeners
    ADD CONSTRAINT fk_h846o4h0w8epx5nxev9f5y69j FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: identity_provider_mapper fk_idpm_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.identity_provider_mapper
    ADD CONSTRAINT fk_idpm_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: idp_mapper_config fk_idpmconfig; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.idp_mapper_config
    ADD CONSTRAINT fk_idpmconfig FOREIGN KEY (idp_mapper_id) REFERENCES public.identity_provider_mapper(id);


--
-- Name: web_origins fk_lojpho213xcx4wnkog82ssrfy; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.web_origins
    ADD CONSTRAINT fk_lojpho213xcx4wnkog82ssrfy FOREIGN KEY (client_id) REFERENCES public.client(id);


--
-- Name: org_invitation fk_org_invitation_org; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.org_invitation
    ADD CONSTRAINT fk_org_invitation_org FOREIGN KEY (organization_id) REFERENCES public.org(id) ON DELETE CASCADE;


--
-- Name: scope_mapping fk_ouse064plmlr732lxjcn1q5f1; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.scope_mapping
    ADD CONSTRAINT fk_ouse064plmlr732lxjcn1q5f1 FOREIGN KEY (client_id) REFERENCES public.client(id);


--
-- Name: protocol_mapper fk_pcm_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.protocol_mapper
    ADD CONSTRAINT fk_pcm_realm FOREIGN KEY (client_id) REFERENCES public.client(id);


--
-- Name: credential fk_pfyr0glasqyl0dei3kl69r6v0; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.credential
    ADD CONSTRAINT fk_pfyr0glasqyl0dei3kl69r6v0 FOREIGN KEY (user_id) REFERENCES public.user_entity(id);


--
-- Name: protocol_mapper_config fk_pmconfig; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.protocol_mapper_config
    ADD CONSTRAINT fk_pmconfig FOREIGN KEY (protocol_mapper_id) REFERENCES public.protocol_mapper(id);


--
-- Name: default_client_scope fk_r_def_cli_scope_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.default_client_scope
    ADD CONSTRAINT fk_r_def_cli_scope_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: required_action_provider fk_req_act_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.required_action_provider
    ADD CONSTRAINT fk_req_act_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: resource_uris fk_resource_server_uris; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.resource_uris
    ADD CONSTRAINT fk_resource_server_uris FOREIGN KEY (resource_id) REFERENCES public.resource_server_resource(id);


--
-- Name: role_attribute fk_role_attribute_id; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.role_attribute
    ADD CONSTRAINT fk_role_attribute_id FOREIGN KEY (role_id) REFERENCES public.keycloak_role(id);


--
-- Name: realm_supported_locales fk_supported_locales_realm; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.realm_supported_locales
    ADD CONSTRAINT fk_supported_locales_realm FOREIGN KEY (realm_id) REFERENCES public.realm(id);


--
-- Name: user_federation_config fk_t13hpu1j94r2ebpekr39x5eu5; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_federation_config
    ADD CONSTRAINT fk_t13hpu1j94r2ebpekr39x5eu5 FOREIGN KEY (user_federation_provider_id) REFERENCES public.user_federation_provider(id);


--
-- Name: user_group_membership fk_user_group_user; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.user_group_membership
    ADD CONSTRAINT fk_user_group_user FOREIGN KEY (user_id) REFERENCES public.user_entity(id);


--
-- Name: policy_config fkdc34197cf864c4e43; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.policy_config
    ADD CONSTRAINT fkdc34197cf864c4e43 FOREIGN KEY (policy_id) REFERENCES public.resource_server_policy(id);


--
-- Name: identity_provider_config fkdc4897cf864c4e43; Type: FK CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.identity_provider_config
    ADD CONSTRAINT fkdc4897cf864c4e43 FOREIGN KEY (identity_provider_id) REFERENCES public.identity_provider(internal_id);


--
-- PostgreSQL database dump complete
--

\unrestrict 5ONxSmOqxfivBLFIivHSQgzOKa0tfkA75b0Ksi9wu79T6JWYV35M2BJtWGKhXCl

