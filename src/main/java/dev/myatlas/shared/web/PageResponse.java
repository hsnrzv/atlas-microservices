package dev.myatlas.shared.web;

import java.util.List;
import java.util.function.Function;

import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.Schema.RequiredMode;
import org.springframework.data.domain.Page;

/** The page envelope of API-CONTRACT §6, shaped like Spring Data's {@code PagedModel}. */
public record PageResponse<T>(@Schema(requiredMode = RequiredMode.REQUIRED) List<T> content,
		@Schema(requiredMode = RequiredMode.REQUIRED) PageMetadata page) {

	public static <S, T> PageResponse<T> of(Page<S> page, Function<? super S, ? extends T> mapper) {
		List<T> content = page.getContent().stream().<T>map(mapper).toList();
		return new PageResponse<>(content, new PageMetadata(page.getSize(), page.getNumber(),
				page.getTotalElements(), page.getTotalPages()));
	}

	@Schema(name = "PageMetadata")
	public record PageMetadata(@Schema(requiredMode = RequiredMode.REQUIRED) long size,
			@Schema(requiredMode = RequiredMode.REQUIRED) long number,
			@Schema(requiredMode = RequiredMode.REQUIRED) long totalElements,
			@Schema(requiredMode = RequiredMode.REQUIRED) long totalPages) {
	}

}
