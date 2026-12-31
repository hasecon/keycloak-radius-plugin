package com.github.vzakharchenko.radius.dm.logout;

import com.github.vzakharchenko.radius.dm.models.DisconnectMessageModel;
import com.github.vzakharchenko.radius.models.NasClient;
import org.tinyradius.dictionary.Dictionary;

/**
 * A Disconnect-Request that is ready to be sent. Everything it needs was read inside a
 * transaction, so it can be sent without one.
 *
 * @param session    the record of the RADIUS session to end
 * @param dictionary the dictionary to build the packet with
 * @param client     the device, as radius.config describes it: its secret signs the request
 */
public record DisconnectJob(DisconnectMessageModel session, Dictionary dictionary,
                            NasClient client) {
}
