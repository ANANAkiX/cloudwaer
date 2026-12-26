package com.cloudwaer.job.serve.core.alarm;

import com.cloudwaer.job.serve.core.model.XxlJobInfo;
import com.cloudwaer.job.serve.core.model.XxlJobLog;

/**
 * @author xuxueli 2020-01-19
 */
public interface JobAlarm {

    /**
     * job alarm
     *
     * @param info
     * @param jobLog
     * @return
     */
    public boolean doAlarm(XxlJobInfo info, XxlJobLog jobLog);

}
