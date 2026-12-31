package com.github.vzakharchenko.radius.dm.api;

import com.github.vzakharchenko.radius.dm.models.RadiusInfoModel;
import com.github.vzakharchenko.radius.dm.models.RadiusServiceModel;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import org.jboss.resteasy.reactive.NoCache;
import org.keycloak.services.resource.RealmResourceProvider;
import org.keycloak.utils.MediaType;

/**
 * REST API on the RADIUS sessions of a realm, at {@code /realms/{realm}/radius}.
 * Callers need a bearer token with a client role of a RADIUS client of that realm:
 * {@code view-radius-sessions} to read, {@code manage-radius-sessions} to end a session.
 */
public interface RadiusService extends RealmResourceProvider {

    /**
     * Connection and user information of one active session.
     *
     * @param ip              the address the NAS gave the user (Framed-IP-Address)
     * @param calledStationId the Called-Station-Id the session was accounted with
     * @return the session, or an empty object if there is none
     */
    @GET
    @Path("v1/radius/users")
    @NoCache
    @Produces(MediaType.APPLICATION_JSON)
    RadiusServiceModel getActiveUser(@QueryParam("ip") String ip,
                                     @QueryParam("calledStationId") String calledStationId);

    /**
     * Ends the Keycloak session that belongs to an active RADIUS session. This changes state,
     * so it is a POST and needs {@code manage-radius-sessions}.
     *
     * @param ip              the address the NAS gave the user (Framed-IP-Address)
     * @param calledStationId the Called-Station-Id the session was accounted with
     * @return the session that was ended, or an empty object if there was none
     */
    @POST
    @Path("v1/radius/logout")
    @NoCache
    @Produces(MediaType.APPLICATION_JSON)
    RadiusServiceModel logout(@QueryParam("ip") String ip,
                              @QueryParam("calledStationId") String calledStationId);

    /**
     * Server settings and one page of the active sessions of a Called-Station-Id. The shared
     * secret is not included.
     *
     * @param calledStationId the Called-Station-Id the sessions were accounted with
     * @param first           index of the first session, default 0
     * @param max             page size, default 100 and at most 1000
     * @return udp/radsec/CoA settings and the page of active sessions
     */
    @GET
    @Path("v1/radius/info")
    @NoCache
    @Produces(MediaType.APPLICATION_JSON)
    RadiusInfoModel getRadiusInfo(@QueryParam("calledStationId") String calledStationId,
                                  @QueryParam("first") Integer first,
                                  @QueryParam("max") Integer max);
}
