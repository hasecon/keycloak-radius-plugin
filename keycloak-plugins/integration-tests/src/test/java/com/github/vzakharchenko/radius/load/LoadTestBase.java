package com.github.vzakharchenko.radius.load;

import com.github.vzakharchenko.radius.it.support.LogSecrets;
import com.github.vzakharchenko.radius.load.support.LoadDriver.Device;
import com.github.vzakharchenko.radius.load.support.LoadEnvironment;
import com.github.vzakharchenko.radius.load.support.LoadRealm;
import org.testng.annotations.AfterSuite;
import org.testng.annotations.BeforeSuite;

import java.util.ArrayList;
import java.util.List;

/**
 * What the tests under load share: Keycloak as it runs in production
 * ({@link LoadEnvironment}), started before the first of them and stopped, with the check of
 * its log, after the last.
 */
public abstract class LoadTestBase {

    /** One device in this many plays an intruder: a user of the realm with a wrong password. */
    protected static final int INTRUDER_EVERY = 6;

    @BeforeSuite(alwaysRun = true)
    public void startEnvironment() {
        LoadEnvironment.get();
    }

    @AfterSuite(alwaysRun = true)
    public void stopEnvironment() {
        LoadEnvironment.shutdown();
    }

    protected static LoadEnvironment env() {
        return LoadEnvironment.get();
    }

    /**
     * Devices with users of the realm. Every {@value #INTRUDER_EVERY}th plays an intruder: it
     * sends a wrong password, for a user that no other device logs in.
     */
    protected static List<Device> devices(int count) {
        LogSecrets.sent("wrong password sent by the intruders", LoadRealm.WRONG_PASSWORD);
        int right = LoadRealm.rightUsers(env().users());
        int intruders = LoadRealm.intruderUsers(env().users());
        List<Device> devices = new ArrayList<>(count);
        for (int number = 0; number < count; number++) {
            boolean intruder = number % INTRUDER_EVERY == INTRUDER_EVERY - 1;
            devices.add(intruder
                    ? new Device(LoadRealm.user(right + number % intruders),
                    LoadRealm.WRONG_PASSWORD, false)
                    : new Device(LoadRealm.user(number % right), LoadRealm.PASSWORD, true));
        }
        return devices;
    }
}
