package com.github.vzakharchenko.radius.test;

import javax.crypto.spec.SecretKeySpec;
import org.keycloak.crypto.Algorithm;
import org.keycloak.crypto.KeyUse;
import org.keycloak.crypto.KeyWrapper;
import com.github.vzakharchenko.radius.RadiusHelper;
import com.github.vzakharchenko.radius.client.RadiusLoginProtocolFactory;
import com.github.vzakharchenko.radius.configuration.IRadiusConfiguration;
import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.password.RadiusCredentialModel;
import com.github.vzakharchenko.radius.providers.IRadiusProxyProvider;
import com.github.vzakharchenko.radius.providers.IRadiusServiceProvider;
import com.github.vzakharchenko.radius.radius.dictionary.DictionaryLoader;
import com.github.vzakharchenko.radius.radius.handlers.protocols.AuthProtocol;
import com.github.vzakharchenko.radius.radius.handlers.protocols.ProtocolType;
import com.github.vzakharchenko.radius.radius.handlers.protocols.AuthProtocolFactory;
import com.github.vzakharchenko.radius.radius.handlers.protocols.RadiusAuthProtocolFactory;
import com.github.vzakharchenko.radius.radius.handlers.session.AccountingSessionManager;
import com.github.vzakharchenko.radius.radius.handlers.session.KeycloakSessionUtils;
import com.github.vzakharchenko.radius.radius.handlers.session.PasswordData;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfo;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoBuilder;
import com.github.vzakharchenko.radius.radius.holder.IRadiusUserInfoGetter;
import com.github.vzakharchenko.radius.radius.server.KeycloakRadiusServer;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MultivaluedHashMap;
import org.keycloak.Config;
import org.keycloak.authorization.AuthorizationProvider;
import org.keycloak.authorization.policy.evaluation.PolicyEvaluator;
import org.keycloak.authorization.store.ResourceServerStore;
import org.keycloak.authorization.store.ResourceStore;
import org.keycloak.common.ClientConnection;
import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.credential.CredentialModel;
import org.keycloak.events.EventBuilder;
import org.keycloak.models.*;
import org.keycloak.models.cache.authorization.CachedStoreFactoryProvider;
import org.keycloak.provider.Provider;
import org.keycloak.representations.AccessToken;
import org.keycloak.tracing.NoopTracingProvider;
import org.keycloak.tracing.NoopTracingProviderFactory;
import org.keycloak.tracing.TracingProvider;
import org.keycloak.tracing.TracingProviderFactory;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.mockito.stubbing.Answer;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.BeforeMethod;
import org.tinyradius.attribute.AttributeType;
import org.tinyradius.dictionary.DictionaryParser;
import org.tinyradius.dictionary.WritableDictionary;
import org.tinyradius.packet.AccessRequest;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.stream.Stream;

import static com.github.vzakharchenko.radius.mappers.RadiusSessionPasswordManager.*;
import static jakarta.ws.rs.core.HttpHeaders.AUTHORIZATION;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.testng.Assert.assertNotNull;

public abstract class AbstractRadiusTest {

    public static final String RADIUS_SESSION_ID = "testSessionId";
    public static final String REALM_RADIUS = "realm-radius";
    public static final String REALM_RADIUS_ID = "01234567-89ab-cdef-0123-456789abcdef";
    public static final String REALM_RADIUS_NAME = "RadiusRealmName";
    public static final String CLIENT_ID = "CLIENT_ID";
    public static final String USER = "USER";
    /** Keycloak's store for single use objects; emptied before each test. */
    protected final SingleUseObjects singleUseObjects = new SingleUseObjects();
    @Mock
    protected KeycloakSession session;
    @Mock
    protected KeycloakTransactionManager keycloakTransactionManager;
    @Mock
    protected KeycloakSessionFactory keycloakSessionFactory;
    @Mock
    protected RealmModel realmModel;
    @Mock
    protected ClientModel clientModel;
    @Mock
    protected UserModel userModel;
    @Mock
    protected UserProvider userProvider;
    @Mock
    protected IRadiusConfiguration configuration;
    @Mock
    protected RoleModel radiusRole;

    @Mock
    protected SubjectCredentialManager subjectCredentialManager;
    @Mock
    protected Stream<CredentialModel> stream;

    protected UserSessionProvider userSessionProvider;
    @Mock
    protected UserSessionModel userSessionModel;
    @Mock
    protected AuthenticatedClientSessionModel authenticatedClientSessionModel;
    @Mock
    protected ClientConnection clientConnection;
    @Mock
    protected AuthProtocolFactory radiusAuthProtocolFactory;
    @Mock
    protected AuthProtocol authProtocol;
    @Mock
    protected KeycloakContext keycloakContext;
    @Mock
    protected KeycloakUriInfo keycloakUriInfo;
    @Mock
    protected HttpHeaders httpHeaders;
    @Mock
    protected EntityManager entityManager;
    @Mock
    protected TypedQuery query;
    @Mock
    protected IRadiusServiceProvider radiusServiceProvider;
    protected WritableDictionary realDictionary;
    @Mock
    protected IRadiusUserInfoBuilder radiusUserInfoBuilder;
    @Mock
    protected IRadiusUserInfoGetter radiusUserInfoGetter;
    @Mock
    protected IRadiusUserInfo radiusUserInfo;
    protected EventBuilder eventBuilder;
    protected AccessToken accessToken;
    protected AuthorizationProvider authorizationProvider;
    @Mock
    protected PolicyEvaluator policyEvaluator;
    @Mock
    protected ResourceServerStore resourceServerStore;
    @Mock
    protected ResourceStore resourceStore;
    @Mock
    protected RealmProvider realmProvider;
    @Mock
    protected RoleProvider roleProvider;
    @Mock
    protected ClientProvider clientProvider;

    protected Map<Class, Provider> providerByClass = new HashMap<>();

    protected List<? extends Object> resetMock() {
        return null;
    }


    void resetStatic() {
        try {
            RadiusConfigHelper.setConfiguration(configuration);
            RadiusAuthProtocolFactory.setInstance(radiusAuthProtocolFactory);
            RadiusHelper.setRealmAttributes(Collections.singletonList(REALM_RADIUS));
            RadiusHelper.setServiceMap(Map.of("sName", List.of(radiusServiceProvider)));
            KeycloakSessionUtils.context(session, radiusUserInfoGetter);
            DictionaryLoader.getInstance().setWritableDictionary(realDictionary);

        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @BeforeMethod
    public void beforeRadiusMethod() {
        reset(session);
        reset(keycloakTransactionManager);
        reset(keycloakSessionFactory);
        reset(realmModel);
        reset(clientModel);
        reset(userModel);
        reset(userProvider);
        reset(configuration);
        reset(radiusRole);
        reset(subjectCredentialManager);
        reset(stream);
        reset(userSessionModel);
        reset(clientConnection);
        reset(radiusAuthProtocolFactory);
        reset(authProtocol);
        reset(keycloakContext);
        reset(httpHeaders);
        reset(keycloakUriInfo);
        reset(entityManager);
        reset(radiusServiceProvider);
        reset(authenticatedClientSessionModel);
        reset(query);
        reset(radiusUserInfo);
        reset(radiusUserInfoBuilder);
        reset(radiusUserInfoGetter);
        reset(policyEvaluator);
        reset(resourceServerStore);
        reset(resourceStore);
        reset(realmProvider);
        reset(roleProvider);

        providerByClass.clear();
        accessToken = new AccessToken();

        TracingProviderFactory tracingProviderFactory = new NoopTracingProviderFactory();
        TracingProvider tracingProvider = new NoopTracingProvider();

        authorizationProvider = new
                AuthorizationProvider(session, realmModel, policyEvaluator);
        Answer<Object> providerAnswer = invocation -> {
            Object parameter = invocation.getArguments()[0];
            Class<? extends Provider> classToMock = (Class<? extends Provider>) parameter;
            Provider provider = providerByClass.get(classToMock);
            if (provider == null && classToMock != null) {
                if (classToMock == AuthorizationProvider.class) {
                    provider = authorizationProvider;
                } else {
                    provider = mock(classToMock);
                }
                providerByClass.put(classToMock, provider);
            }
            return provider;
        };
        Answer<Object> providerAnswers = invocation -> {
            Object parameter = invocation.getArguments()[0];
            Class<? extends Provider> classToMock = (Class<? extends Provider>) parameter;
            Provider provider = providerByClass.get(classToMock);
            if (provider == null && classToMock != null) {
                if (classToMock == AuthorizationProvider.class) {
                    provider = authorizationProvider;
                } else {
                    provider = mock(classToMock);
                }
                providerByClass.put(classToMock, provider);
            }
            HashSet<Object> set = new HashSet<>();
            set.add(provider);
            return set;
        };

        when(keycloakSessionFactory.create()).thenReturn(session);
        when(keycloakSessionFactory.getProviderFactory(eq(TracingProvider.class)))
                .thenReturn(tracingProviderFactory);
        when(session.getProvider(any())).thenAnswer(providerAnswer);
        when(session.getProvider(any(), anyString())).thenAnswer(providerAnswer);
        when(session.getAllProviders(any())).thenAnswer(providerAnswers);
        when(session.getTransactionManager()).thenReturn(keycloakTransactionManager);
        KeyManager keyManager = mock(KeyManager.class);
        KeyWrapper realmHmacKey = new KeyWrapper();
        realmHmacKey.setSecretKey(new SecretKeySpec(new byte[64], "HmacSHA512"));
        when(session.keys()).thenReturn(keyManager);
        when(keyManager.getActiveKey(any(), eq(KeyUse.SIG), eq(Algorithm.HS512)))
                .thenReturn(realmHmacKey);
        when(session.getContext()).thenReturn(keycloakContext);
        when(session.roles()).thenReturn(roleProvider);
        when(session.clients()).thenReturn(clientProvider);
        when(session.getProvider(eq(TracingProvider.class))).thenReturn(tracingProvider);
        when(keycloakContext.getRealm()).thenReturn(realmModel);
        when(keycloakContext.getConnection()).thenReturn(clientConnection);
        when(keycloakContext.getClient()).thenReturn(clientModel);
        when(keycloakContext.getUri()).thenReturn(keycloakUriInfo);
        when(radiusUserInfo.getActivePassword()).thenReturn("secret");
        when(radiusUserInfo.getClientConnection()).thenReturn(clientConnection);
        when(radiusUserInfo.getUserModel()).thenReturn(userModel);
        when(radiusUserInfo.getRealmModel()).thenReturn(realmModel);
        when(radiusUserInfo.getRadiusSecret()).thenReturn("secret");
        when(radiusUserInfo.getClientModel()).thenReturn(clientModel);
        when(radiusUserInfo.getPasswords()).thenReturn(
                Collections.singletonList(
                        PasswordData.create("secret")));
        when(radiusUserInfo.getAddress()).thenReturn(new InetSocketAddress(0));
        when(radiusUserInfoGetter.getBuilder()).thenReturn(radiusUserInfoBuilder);
        when(radiusUserInfoGetter.getRadiusUserInfo()).thenReturn(radiusUserInfo);
        when(radiusUserInfoBuilder
                .getRadiusUserInfoGetter()).thenReturn(radiusUserInfoGetter);
        when(session.getAttribute("RADIUS_INFO", IRadiusUserInfoGetter.class))
                .thenReturn(radiusUserInfoGetter);
        when(keycloakTransactionManager.isActive()).thenReturn(true);
        when(keycloakTransactionManager.getRollbackOnly()).thenReturn(false);
        when(session.getKeycloakSessionFactory()).thenReturn(keycloakSessionFactory);
        // like a proxy provider without an upstream server: there is no call to make
        when(session.getProvider(IRadiusProxyProvider.class)
                .prepare(any(), any())).thenReturn(null);
        userSessionProvider = session.getProvider(UserSessionProvider.class);
        assertNotNull(userSessionProvider);
        when(session.sessions()).thenReturn(userSessionProvider);
        singleUseObjects.clear();
        when(session.singleUseObjects()).thenReturn(singleUseObjects);
        when(session.realms()).thenReturn(realmProvider);
        when(clientModel.getRealm()).thenReturn(realmModel);
        when(clientModel.getClientId()).thenReturn(CLIENT_ID);
        when(clientModel.getId()).thenReturn(CLIENT_ID);
        when(realmModel.getClientById(CLIENT_ID)).thenReturn(clientModel);
        when(userModel.getId()).thenReturn(USER);
        when(clientModel.getProtocol()).thenReturn(RadiusLoginProtocolFactory.RADIUS_PROTOCOL);
        when(clientModel.isEnabled()).thenReturn(true);
        when(realmProvider.getRealm(REALM_RADIUS_ID)).thenReturn(realmModel);
        when(realmProvider.getRealmByName(REALM_RADIUS_NAME)).thenReturn(realmModel);
        // next one is needed for EventLoggerUtils in case an error is raised
        when(realmProvider.getRealmByName(Config.getAdminRealm())).thenReturn(realmModel);
        when(realmProvider.getRealmsStream()).thenAnswer(i -> Stream.of(realmModel));
        when(realmModel.getClientByClientId(CLIENT_ID)).thenReturn(clientModel);
        when(realmModel.getName()).thenReturn(REALM_RADIUS_NAME);
        when(realmModel.getId()).thenReturn(REALM_RADIUS_ID);
        when(realmModel.isEventsEnabled()).thenReturn(false);
        when(realmModel.isEnabled()).thenReturn(true);
        when(realmModel.isBruteForceProtected()).thenReturn(true);
        when(realmModel.getAttributes()).thenReturn(new HashMap<>());
        when(realmModel.getClientsStream()).thenAnswer(i -> Stream.of(clientModel));
        when(session.users()).thenReturn(userProvider);
        when(userProvider.getUserByUsername(realmModel, USER)).thenReturn(userModel);
        when(userProvider.getUserById(realmModel, USER)).thenReturn(userModel);
        when(userProvider.getUserByEmail(realmModel, USER)).thenReturn(userModel);
        when(userModel.getUsername()).thenReturn(USER);
        when(userModel.getEmail()).thenReturn(USER);
        when(userModel.isEnabled()).thenReturn(true);
        when(userModel.hasRole(radiusRole)).thenReturn(true);
        when(userModel.getAttributes()).thenReturn(new HashMap<>());
        when(userModel.credentialManager()).thenReturn(subjectCredentialManager);
        when(configuration.getRadiusSettings())
                .thenReturn(ModelBuilder.createRadiusServerSettings());
        when(subjectCredentialManager
                .getStoredCredentialsByTypeStream(
                        RadiusCredentialModel.TYPE))
                .thenReturn(Stream.of(
                        ModelBuilder.createCredentialModel()));
        when(userSessionProvider.getUserSessionsStream(realmModel, userModel))
                .thenAnswer(i -> Stream.of(userSessionModel));
        when(userSessionProvider.getUserSession(eq(realmModel), anyString()))
                .thenReturn(userSessionModel);
        when(userSessionProvider
                .createUserSession(eq(null), any(), any(), anyString(), anyString(),
                        anyString(), eq(false), anyString(), anyString(),
                        eq(UserSessionModel.SessionPersistenceState.PERSISTENT)))
                .thenReturn(userSessionModel);
        when(userSessionProvider
                .createUserSession(eq(null), any(), any(), any(), any(),
                        eq("radius"), eq(false), isNull(), isNull(),
                eq(UserSessionModel.SessionPersistenceState.PERSISTENT)))
                .thenReturn(userSessionModel);
        when(userSessionProvider
                .createClientSession(realmModel, clientModel, userSessionModel))
                .thenReturn(authenticatedClientSessionModel);
        when(userSessionModel.getNote(RADIUS_SESSION_EXPIRATION))
                .thenReturn(String.valueOf(Integer.MAX_VALUE));
        when(userSessionModel.getNote(RADIUS_SESSION_PASSWORD))
                .thenReturn("123");
        when(userSessionModel.getNote(RADIUS_SESSION_PASSWORD_TYPE))
                .thenReturn("true");

        when(userSessionModel.getRealm()).thenReturn(realmModel);
        when(userSessionModel.getUser()).thenReturn(userModel);
        HashMap<String, AuthenticatedClientSessionModel> sessionModelHashMap =
                new HashMap<>();
        sessionModelHashMap.put("id", authenticatedClientSessionModel);
        when(authenticatedClientSessionModel
                .getNote(AccountingSessionManager.RADIUS_SESSION_ID))
                .thenReturn(RADIUS_SESSION_ID);
        when(authenticatedClientSessionModel.getUserSession())
                .thenReturn(userSessionModel);
        when(userSessionModel.getAuthenticatedClientSessions())
                .thenReturn(
                        sessionModelHashMap);
        when(clientConnection.getRemoteAddr()).thenReturn("111.111.111.112");
        when(authProtocol.getRealm()).thenReturn(realmModel);
        when(authProtocol.verifyPassword(any())).thenReturn(true);
        when(authProtocol.isValid(any())).thenReturn(true);
        when(authProtocol.getType()).thenReturn(ProtocolType.PAP);
        when(authProtocol.consumeOtp()).thenReturn(true);
        JpaConnectionProvider jpaConnectionProvider = session
                .getProvider(JpaConnectionProvider.class);
        when(jpaConnectionProvider.getEntityManager())
                .thenReturn(entityManager);
        when(entityManager.createQuery(anyString(), any()))
                .thenReturn(query);


        eventBuilder = new EventBuilder(realmModel,
                session,
                clientConnection);
        List<?> objects = resetMock();
        if (objects != null) {
            reset(objects.toArray(new Object[objects.size()]));
        }

        when(getProvider(CachedStoreFactoryProvider.class)
                .getResourceServerStore()).thenReturn(resourceServerStore);
        when(getProvider(CachedStoreFactoryProvider.class)
                .getResourceStore()).thenReturn(resourceStore);
        MultivaluedHashMap<String, String> map = new MultivaluedHashMap<>();
        map.add(AUTHORIZATION, "Bearer TEST");
        when(httpHeaders.getRequestHeaders()).thenReturn(map);
        resetStatic();
        initDictionary();
        when(authProtocol.getAccessRequest()).thenReturn(
                new AccessRequest(realDictionary, 0, new byte[16]));
    }

    protected <T extends Provider> T getProvider(Class<T> providerClass) {
        return session.getProvider(providerClass);
    }

    @BeforeClass
    public void beforeRadiusTest() {
        MockitoAnnotations.openMocks(this);
    }

    void initDictionary() {
        try {
            DictionaryParser dictionaryParser = DictionaryParser.newClasspathParser();
            realDictionary = dictionaryParser
                    .parseDictionary("org/tinyradius/dictionary/default_dictionary");
            dictionaryParser
                    .parseDictionary(realDictionary,
                            KeycloakRadiusServer.MS);
            realDictionary.addAttributeType(
                    new AttributeType(253, REALM_RADIUS, "string"));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    protected void enableOtpWithoutPassword() {
        reset(configuration);
        when(configuration.getRadiusSettings())
                .thenReturn(ModelBuilder.createRadiusOtpServerSettings());
        RadiusConfigHelper.setConfiguration(configuration);
    }
}
