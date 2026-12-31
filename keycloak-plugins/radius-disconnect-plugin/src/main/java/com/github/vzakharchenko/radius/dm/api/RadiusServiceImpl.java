package com.github.vzakharchenko.radius.dm.api;

import com.github.vzakharchenko.radius.client.RadiusLoginProtocolFactory;
import com.github.vzakharchenko.radius.configuration.RadiusConfigHelper;
import com.github.vzakharchenko.radius.dm.jpa.DmTableManager;
import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.dm.models.RadiusInfoModel;
import com.github.vzakharchenko.radius.dm.models.RadiusServiceModel;
import com.github.vzakharchenko.radius.event.log.LogText;
import com.github.vzakharchenko.radius.models.RadiusServerSettings;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotAuthorizedException;
import org.jboss.logging.Logger;
import org.keycloak.models.ClientModel;
import org.keycloak.models.GroupModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.RoleModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.UserSessionModel;
import org.keycloak.representations.AccessToken;

import java.util.ArrayList;
import java.util.List;

import static com.github.vzakharchenko.radius.dm.api.RadiusServiceFactory.MANAGE_SESSIONS_ROLE;
import static com.github.vzakharchenko.radius.dm.api.RadiusServiceFactory.VIEW_SESSIONS_ROLE;

/**
 * The session REST API of one request. An instance belongs to exactly one
 * {@link KeycloakSession}; the factory creates a new one for every request.
 */
public class RadiusServiceImpl implements RadiusService {

    public static final int DEFAULT_PAGE_SIZE = 100;
    public static final int MAX_PAGE_SIZE = 1000;

    private static final Logger LOGGER = Logger.getLogger(RadiusServiceImpl.class);

    private final KeycloakSession session;
    private final DmTableManager tableManager;
    private final KeycloakStaticHelper keycloakStaticHelper;

    public RadiusServiceImpl(KeycloakSession session,
                             DmTableManager tableManager,
                             KeycloakStaticHelper keycloakStaticHelper) {
        this.session = session;
        this.tableManager = tableManager;
        this.keycloakStaticHelper = keycloakStaticHelper;
    }

    @Override
    public Object getResource() {
        return this;
    }

    @Override
    public void close() {
        // nothing to release
    }

    private boolean hasRole(AccessToken token, ClientModel client, String role) {
        AccessToken.Access access = token.getResourceAccess(client.getClientId());
        return access != null && access.isUserInRole(role);
    }

    /**
     * The caller needs one of the given client roles on an enabled RADIUS client of this realm.
     * Realm roles do not count: the API is delegated per RADIUS client.
     */
    protected void checkToken(String... roles) {
        AccessToken accessToken = keycloakStaticHelper.getAccessToken(session);
        if (accessToken == null) {
            throw new NotAuthorizedException("Bearer");
        }
        boolean allowed = session.getContext().getRealm().getClientsStream()
                .filter(client -> RadiusLoginProtocolFactory.RADIUS_PROTOCOL
                        .equalsIgnoreCase(client.getProtocol()) && client.isEnabled())
                .anyMatch(client -> List.of(roles).stream()
                        .anyMatch(role -> hasRole(accessToken, client, role)));
        if (!allowed) {
            LOGGER.warnf("RADIUS session API refused for %s in realm %s: the token has none "
                            + "of the client roles %s", LogText.safe(accessToken.getSubject()),
                    session.getContext().getRealm().getName(), List.of(roles));
            throw new ForbiddenException("UnAuthorized");
        }
    }

    private void transform(RadiusServiceModel rsm,
                           DisconnectMessageModel dmm) {
        rsm.setAddress(dmm.getAddress());
        rsm.setCallingStationId(dmm.getCallingStationId());
        rsm.setCalledStationId(dmm.getCalledStationId());
        rsm.setClientId(dmm.getClientId());
        rsm.setNasIp(dmm.getNasIp());
        rsm.setUserName(dmm.getUserName());
        rsm.setFramedIp(dmm.getFramedIp());
        rsm.setSessionId(dmm.getKeycloakSessionId());
    }

    private RadiusServiceModel transform(DisconnectMessageModel dmm) {
        RealmModel realm = session.getContext().getRealm();
        RadiusServiceModel rsm = new RadiusServiceModel();
        transform(rsm, dmm);
        List<String> roles = new ArrayList<>();
        List<String> groups = new ArrayList<>();
        // the account may have been deleted while its RADIUS session is still on record
        UserModel userModel = session.users().getUserById(realm, dmm.getUserId());
        if (userModel != null) {
            roles.addAll(userModel.getRoleMappingsStream().map(RoleModel::getName).toList());
            groups.addAll(userModel.getGroupsStream().map(GroupModel::getName).toList());
        }
        rsm.setRoles(roles);
        rsm.setGroups(groups);
        return rsm;
    }

    private RadiusServiceModel activeUser(String ip, String calledStationId) {
        DisconnectMessageModel dmm =
                tableManager.getActiveSession(session.getContext()
                        .getRealm().getId(), ip, calledStationId);
        return dmm == null ? new RadiusServiceModel() : transform(dmm);
    }

    @Override
    public RadiusServiceModel getActiveUser(String ip, String calledStationId) {
        checkToken(VIEW_SESSIONS_ROLE, MANAGE_SESSIONS_ROLE);
        return activeUser(ip, calledStationId);
    }

    @Override
    public RadiusServiceModel logout(String ip, String calledStationId) {
        checkToken(MANAGE_SESSIONS_ROLE);
        RadiusServiceModel rsm = activeUser(ip, calledStationId);
        if (rsm.getFramedIp() != null) {
            RealmModel realm = session.getContext().getRealm();
            UserSessionModel userSession = session.sessions()
                    .getUserSession(realm, rsm.getSessionId());
            if (userSession != null) {
                session.sessions().removeUserSession(realm, userSession);
            }
        }
        return rsm;
    }

    private static int pageSize(Integer max) {
        return max == null || max < 1 ? DEFAULT_PAGE_SIZE : Math.min(max, MAX_PAGE_SIZE);
    }

    @Override
    public RadiusInfoModel getRadiusInfo(String calledStationId, Integer first, Integer max) {
        checkToken(VIEW_SESSIONS_ROLE, MANAGE_SESSIONS_ROLE);
        RadiusInfoModel radiusInfoModel = new RadiusInfoModel();
        RadiusServerSettings radiusSettings = RadiusConfigHelper.getConfig().getRadiusSettings();
        radiusInfoModel.setUdpRadius(radiusSettings.isUseUdpRadius());
        radiusInfoModel.setRadsec(radiusSettings.getRadSecSettings().isUseRadSec());
        radiusInfoModel.setCoaPort(radiusSettings.getCoASettings().getCoaPort());
        radiusInfoModel.setUseCoA(radiusSettings.getCoASettings().isUseCoAPackage());
        // the shared secret is deliberately not part of this answer
        List<DisconnectMessageModel> sessions = tableManager.getAllActiveSessions(
                session.getContext().getRealm().getId(), calledStationId,
                first == null || first < 0 ? 0 : first, pageSize(max));
        radiusInfoModel.setActiveSessions(sessions.stream().map(this::transform).toList());
        return radiusInfoModel;
    }
}
