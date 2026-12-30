package com.cloudwaer.common.mq.setting;

import com.cloudwaer.common.core.constant.CommonConstants;
import com.cloudwaer.common.core.config.GlobalSettingRefreshAware;
import com.cloudwaer.common.core.service.GlobalSettingService;
import com.cloudwaer.common.mq.log.MqLogRecorder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.ExchangeTypes;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;

import java.util.List;

/**
 * 设置发布广播的消费端：每个服务实例匿名队列绑定 fanout 交换机，收到事件后 {@code refresh()} 设置快照并通知
 * {@link GlobalSettingRefreshAware}（与 Redis pub/sub 通道同语义）。
 *
 * <p>
 * 消费结果同步记入 mq_message_log（consume）；记录失败不影响消费。
 * </p>
 *
 * @author cloudwaer
 */
@Slf4j
public class SettingRefreshMqListener {

	private final GlobalSettingService globalSettingService;

	private final List<GlobalSettingRefreshAware> refreshAwareList;

	private final MqLogRecorder mqLogRecorder;

	public SettingRefreshMqListener(GlobalSettingService globalSettingService,
			List<GlobalSettingRefreshAware> refreshAwareList, MqLogRecorder mqLogRecorder) {
		this.globalSettingService = globalSettingService;
		this.refreshAwareList = refreshAwareList == null ? List.of() : refreshAwareList;
		this.mqLogRecorder = mqLogRecorder;
	}

	@RabbitListener(bindings = @QueueBinding(value = @Queue(value = "", durable = "false", autoDelete = "true"),
			exchange = @Exchange(name = CommonConstants.MQ_SETTING_REFRESH_EXCHANGE, type = ExchangeTypes.FANOUT,
					durable = "true"),
			key = ""))
	public void onRefresh(String publishTime) {
		long start = System.currentTimeMillis();
		log.info("[SettingMq] 收到设置发布广播，刷新本地快照: publishTime={}", publishTime);
		try {
			globalSettingService.refresh();
			for (GlobalSettingRefreshAware aware : refreshAwareList) {
				try {
					aware.onGlobalSettingRefreshed();
				}
				catch (Exception e) {
					log.warn("设置刷新感知回调失败: {}", e.getMessage());
				}
			}
			mqLogRecorder.recordConsume(CommonConstants.MQ_SETTING_REFRESH_EXCHANGE, publishTime, true, null,
					"setting-refresh", (int) (System.currentTimeMillis() - start));
		}
		catch (Exception e) {
			mqLogRecorder.recordConsume(CommonConstants.MQ_SETTING_REFRESH_EXCHANGE, publishTime, false, e.getMessage(),
					"setting-refresh", (int) (System.currentTimeMillis() - start));
			throw e;
		}
	}

}
