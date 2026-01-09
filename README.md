# wso2-is-7-custom-handler
This repository can be used for adding a claim to a user when sigining up

This requires java 17 - 21 version to run and maven 3.9.9

Following configurations has to be there in uniqueid.properties file, this file needs to go to wso2is-7.2.0/repository/conf

        # Tenant restriction
    uniqueid.targetTenant=test.com

    # Claims (IS local claim URIs)
    uniqueid.claim.externalId=http://wso2.org/claims/externalid
    uniqueid.claim.extendedExternalId=http://wso2.org/claims/extendedExternalId

    # Secondary store domain within the tenant
    uniqueid.secondaryUserstoreDomain=EUM2

    # JNDI datasource used by allocator
    uniqueid.allocatorDatasourceJndi=jdbc/UEM_STORE
    uniqueid.allocatorDatasourceName=UEM_STORE

    # Baseline; first allocated ID will be baseline+1
    uniqueid.startBaseline=100000


Following needs to be added to deployment.toml file, You can use any database as nessasary, Here I have used postgres 

    [datasource.UEM_STORE]
    id = "UEM_STORE"
    url = "jdbc:postgresql://localhost:5432/wso2is_db"
    username = "wso2is"
    password = "wso2ispass"
    driver = "org.postgresql.Driver"

    [[event_handler]]
    name = "UniqueIDSelfSignupHandler"
    subscriptions = ["POST_ADD_USER"]


Following table and insert has to be added the above configured DB.

    CREATE TABLE IF NOT EXISTS unique_id_seq (
      tenant_domain VARCHAR(255) NOT NULL PRIMARY KEY,
      current_val   BIGINT NOT NULL
    );


    INSERT INTO unique_id_seq (tenant_domain, current_val)
    SELECT 'test.com', 100000
    WHERE NOT EXISTS (SELECT 1 FROM unique_id_seq WHERE tenant_domain = 'test.com');


To compile to the project use the following command

    mvn clean install

Compiled uniqueid-event-handler-1.0.0.jar needs to be copied to the following location

    /wso2is-7.2.0/repository/components/dropins

