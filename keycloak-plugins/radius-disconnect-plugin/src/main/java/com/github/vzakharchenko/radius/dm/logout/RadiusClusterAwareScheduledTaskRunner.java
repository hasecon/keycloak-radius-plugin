package com.github.vzakharchenko.radius.dm.logout;

import org.jboss.logging.Logger;
import org.keycloak.cluster.ClusterProvider;
import org.keycloak.cluster.ExecutionResult;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.services.scheduled.ScheduledTaskRunner;
import org.keycloak.timer.ScheduledTask;

/**
 * Runs a task on one cluster node per interval.
 * <p>
 * The lock key is passed in explicitly: a task given as a lambda has a class name that differs
 * per JVM, which would make every node believe it holds a different lock.
 * The transaction is opened and committed by {@link ScheduledTaskRunner#run()}.
 */
public class RadiusClusterAwareScheduledTaskRunner extends ScheduledTaskRunner {
    private static final Logger LOGGER = Logger
            .getLogger(RadiusClusterAwareScheduledTaskRunner.class);
    private final int intervalSecs;
    private final String taskKey;

    public RadiusClusterAwareScheduledTaskRunner(KeycloakSessionFactory sessionFactory,
                                                 ScheduledTask task, String taskKey,
                                                 long intervalMillis) {
        super(sessionFactory, task);
        this.taskKey = taskKey;
        this.intervalSecs = (int) (intervalMillis / 1000L);
    }

    @Override
    protected void runTask(final KeycloakSession session) {
        ClusterProvider clusterProvider = session.getProvider(ClusterProvider.class);
        ExecutionResult<Void> result = clusterProvider
                .executeIfNotExecuted(taskKey, intervalSecs, () -> {
                    task.run(session);
                    return null;
                });
        if (result.isExecuted()) {
            LOGGER.debugf("Executed scheduled task %s", taskKey);
        } else {
            LOGGER.debugf("Skipped execution of task %s as other cluster node is executing it",
                    taskKey);
        }
    }
}
