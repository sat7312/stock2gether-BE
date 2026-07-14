package com.back.stock2gether.global.apiRes;

public record ApiRes<T>(
	String message,
	T data
) {
}
