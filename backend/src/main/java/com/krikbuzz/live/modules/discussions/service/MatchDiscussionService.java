package com.krikbuzz.live.modules.discussions.service;

import com.krikbuzz.live.modules.matches.service.MatchEventPublisher;
import com.krikbuzz.live.modules.predictions.service.FanParticipantService;
import com.krikbuzz.live.modules.discussions.dto.DiscussionMessageRequest;
import com.krikbuzz.live.modules.discussions.dto.DiscussionMessageResponse;
import com.krikbuzz.live.modules.discussions.dto.DiscussionPageResponse;
import com.krikbuzz.live.modules.predictions.entity.FanParticipant;
import com.krikbuzz.live.modules.matches.entity.Match;
import com.krikbuzz.live.modules.discussions.entity.MatchDiscussionMessage;
import com.krikbuzz.live.modules.discussions.exception.DiscussionMessageNotFoundException;
import com.krikbuzz.live.modules.discussions.exception.InvalidDiscussionQueryException;
import com.krikbuzz.live.modules.matches.exception.MatchNotFoundException;
import com.krikbuzz.live.modules.discussions.repository.MatchDiscussionMessageRepository;
import com.krikbuzz.live.modules.matches.repository.MatchRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Service
public class MatchDiscussionService {

    private final MatchRepository matchRepository;
    private final MatchDiscussionMessageRepository messageRepository;
    private final FanParticipantService participantService;
    private final MatchEventPublisher eventPublisher;

    public MatchDiscussionService(
            MatchRepository matchRepository,
            MatchDiscussionMessageRepository messageRepository,
            FanParticipantService participantService,
            MatchEventPublisher eventPublisher
    ) {
        this.matchRepository = matchRepository;
        this.messageRepository = messageRepository;
        this.participantService = participantService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public DiscussionPageResponse getMessages(
            String matchId,
            Long beforeId,
            Long afterId,
            int limit
    ) {
        findMatch(matchId);
        if (beforeId != null && afterId != null) {
            throw new InvalidDiscussionQueryException("Use either beforeId or afterId, not both.");
        }

        List<MatchDiscussionMessage> rows;
        boolean recoveringNewer = afterId != null;
        if (recoveringNewer) {
            rows = messageRepository.findByMatch_IdAndIdGreaterThanOrderByIdAsc(
                    matchId, afterId, PageRequest.of(0, limit + 1)
            );
        } else if (beforeId != null) {
            rows = messageRepository.findByMatch_IdAndIdLessThanOrderByIdDesc(
                    matchId, beforeId, PageRequest.of(0, limit + 1)
            );
        } else {
            rows = messageRepository.findByMatch_IdOrderByIdDesc(
                    matchId, PageRequest.of(0, limit + 1)
            );
        }
        return toPage(rows, limit, recoveringNewer);
    }

    @Transactional(readOnly = true)
    public void verifyMessageTargetExists(String matchId, Long parentMessageId) {
        findMatch(matchId);
        if (parentMessageId != null) {
            messageRepository.findByIdAndMatch_Id(parentMessageId, matchId)
                    .orElseThrow(() -> new DiscussionMessageNotFoundException(parentMessageId));
        }
    }

    @Transactional
    public DiscussionMessageResponse postMessage(String matchId, DiscussionMessageRequest request) {
        Match match = findMatch(matchId);
        FanParticipant participant = participantService.getOrCreateLocalParticipant(request.participantId());
        return saveMessage(match, participant, null, request.content());
    }

    @Transactional
    public DiscussionMessageResponse reply(
            String matchId,
            long parentMessageId,
            DiscussionMessageRequest request
    ) {
        Match match = findMatch(matchId);
        MatchDiscussionMessage parent = messageRepository
                .findByIdAndMatch_Id(parentMessageId, matchId)
                .orElseThrow(() -> new DiscussionMessageNotFoundException(parentMessageId));
        FanParticipant participant = participantService.getOrCreateLocalParticipant(request.participantId());
        return saveMessage(match, participant, parent, request.content());
    }

    private DiscussionMessageResponse saveMessage(
            Match match,
            FanParticipant participant,
            MatchDiscussionMessage parent,
            String content
    ) {
        MatchDiscussionMessage message = messageRepository.save(new MatchDiscussionMessage(
                match,
                participant,
                parent,
                content.strip()
        ));
        DiscussionMessageResponse response = toResponse(message);
        eventPublisher.publishDiscussionMessage(response);
        return response;
    }

    private DiscussionPageResponse toPage(
            List<MatchDiscussionMessage> rows,
            int limit,
            boolean recoveringNewer
    ) {
        boolean hasMore = rows.size() > limit;
        List<MatchDiscussionMessage> page = new ArrayList<>(rows.subList(0, Math.min(limit, rows.size())));
        Long nextCursor = hasMore && !page.isEmpty()
                ? page.get(page.size() - 1).getId()
                : null;
        if (recoveringNewer) {
            Collections.reverse(page);
        }
        List<DiscussionMessageResponse> messages = page.stream()
                .map(this::toResponse)
                .toList();
        return new DiscussionPageResponse(messages, nextCursor, hasMore);
    }

    private DiscussionMessageResponse toResponse(MatchDiscussionMessage message) {
        MatchDiscussionMessage parent = message.getParentMessage();
        return new DiscussionMessageResponse(
                message.getId(),
                message.getMatch().getId(),
                message.getParticipant().getParticipantId(),
                message.getParticipant().getDisplayName(),
                message.getContent(),
                parent == null ? null : parent.getId(),
                parent == null ? null : parent.getParticipant().getDisplayName(),
                message.getCreatedAt()
        );
    }

    private Match findMatch(String matchId) {
        return matchRepository.findById(matchId)
                .orElseThrow(() -> new MatchNotFoundException(matchId));
    }
}
