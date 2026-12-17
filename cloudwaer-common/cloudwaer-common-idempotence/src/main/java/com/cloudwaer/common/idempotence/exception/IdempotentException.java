package com.cloudwaer.common.idempotence.exception;

import com.cloudwaer.common.core.exception.BusinessException;
import com.cloudwaer.common.core.result.ResultCode;

/**
 * 幂等重复请求异常。
 *
 * @author cloudwaer
 */
public class IdempotentException extends BusinessException {

	public IdempotentException(String message) {
		super(ResultCode.DUPLICATE_REQUEST.getCode(), message);
	}

}
