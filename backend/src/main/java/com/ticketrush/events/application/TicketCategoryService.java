package com.ticketrush.events.application;

import com.ticketrush.common.exception.InvalidEventStateException;
import com.ticketrush.events.Event;
import com.ticketrush.events.EventStatus;
import com.ticketrush.events.TicketCategory;
import com.ticketrush.events.TicketCategoryRepository;
import com.ticketrush.events.api.dto.TicketCategoryRequest;
import com.ticketrush.events.api.dto.TicketCategoryResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class TicketCategoryService {

    private final TicketCategoryRepository categoryRepository;
    private final EventAccessService eventAccessService;

    public TicketCategoryService(
            TicketCategoryRepository categoryRepository,
            EventAccessService eventAccessService
    ) {
        this.categoryRepository = categoryRepository;
        this.eventAccessService = eventAccessService;
    }

    public TicketCategoryResponse create(UUID userId, UUID eventId, TicketCategoryRequest request) {
        Event event = eventAccessService.loadOwned(eventId, userId);
        if (event.getStatus() != EventStatus.DRAFT && event.getStatus() != EventStatus.PUBLISHED) {
            throw new InvalidEventStateException("Categories can only be edited before the sale starts");
        }
        if (categoryRepository.existsByEventIdAndName(eventId, request.name())) {
            throw new InvalidEventStateException("CATEGORY_ALREADY_EXISTS", "Category name already exists for this event");
        }

        TicketCategory category = new TicketCategory();
        category.setEvent(event);
        category.setName(request.name());
        category.setCategoryCode(request.categoryCode());
        category.setPriceMinor(request.priceMinor());
        category.setCurrency(request.currency());
        category.setDescription(request.description());

        return toResponse(categoryRepository.save(category));
    }

    @Transactional(readOnly = true)
    public List<TicketCategoryResponse> list(UUID eventId) {
        eventAccessService.load(eventId);
        return categoryRepository.findByEventIdOrderByCategoryCodeAscNameAsc(eventId).stream()
                .map(this::toResponse)
                .toList();
    }

    private TicketCategoryResponse toResponse(TicketCategory category) {
        return new TicketCategoryResponse(
                category.getId(),
                category.getName(),
                category.getCategoryCode(),
                category.getPriceMinor(),
                category.getCurrency(),
                category.getDescription()
        );
    }
}
