package com.mrleonardos.codecore.internal.net;

import org.apache.logging.log4j.Logger;

import com.mrleonardos.codecore.api.net.NetChannel;
import com.mrleonardos.codecore.internal.schedule.SchedulerImpl;

@FunctionalInterface
public interface ChannelFactory {

    NetChannel create(String name, SchedulerImpl scheduler, Logger log);
}
