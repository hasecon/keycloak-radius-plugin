# LDAP Radius with OTP Password Example (Google Authenticator)

> **Demonstration code.** Known passwords and secrets, a development Keycloak, and a RADIUS client
> library that is no longer maintained. Do not copy it into production. Read
> [Running an example](../README.md#running-an-example) first.

# Build and Start
1. Run Keycloak, OpenLDAP and phpLDAPadmin with Docker Compose. Keycloak needs an administrator
   and a `radius.config`; both are yours to make:
    ```sh
    cd Examples/LdapOtpExample
    printf 'KC_BOOTSTRAP_ADMIN_USERNAME=admin\nKC_BOOTSTRAP_ADMIN_PASSWORD=%s\n' "$(openssl rand -base64 18)" > .env
    cp ../../keycloak/build/ext/config/radius.config.example radius.config
    # edit radius.config: a client for the address Keycloak sees (the Docker gateway),
    # a random "sharedSecret", and "requireMessageAuthenticator": false for this example
    docker compose up --build
    ```  
2. add user account to openldap  
    2.1 login http://localhost:8080/ with login: **cn=admin,dc=example,dc=org** and password=**admin** ![ldap1](../../docs/ldap1.png)  
    2.2 add "Courier Mail: Account" ![ldap2](../../docs/ldap2.png) ![ldap2](../../docs/ldap3.png)  
3. open [http://localhost:8090/](http://localhost:8090/)  
4. login with the administrator from your `.env` file  
5. sync LDAP Users ![ldap4](../../docs/ldap4.png) ![ldap5](../../docs/ldap5.png)  
6. Configure OTP  
 6.1 imporsonate user and logout ![ldap6](../../docs/ldap6.png)  ![ldap7](../../docs/ldap7.png)  
 6.2 Click "Sign In"![ldap8](../../docs/ldap8.png)  
7. install example  
```
cd Examples/LdapOtpExample
npm ci
node server.js
```
8. open [http://localhost:3001/](http://localhost:3001/)  
9. type login **vaszakharchenko@gmail.com** password: **test```<OTP_CODE>```** ![ldap9](../../docs/ldap9.png)  
9. click the "connect To Radius Server"  
  
"SUCCESS"



