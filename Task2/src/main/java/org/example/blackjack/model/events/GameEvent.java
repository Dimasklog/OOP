package org.example.blackjack.model.events;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/**
 * Событие игровой раздачи.
 * Содержит информацию о допустимых типах событий
 * для сериализации и десериализации JSON.
 */
@JsonTypeInfo(
        use = JsonTypeInfo.Id.NAME,
        property = "type"
)
@JsonSubTypes({
        @JsonSubTypes.Type(
                value = BetPlacedEvent.class,
                name = "BET_PLACED"
        ),
        @JsonSubTypes.Type(
                value = PhaseChangedEvent.class,
                name = "PHASE_CHANGED"
        ),
        @JsonSubTypes.Type(
                value = PlayerActionEvent.class,
                name = "PLAYER_ACTION"
        ),
        @JsonSubTypes.Type(
                value = HandSettledEvent.class,
                name = "HAND_SETTLED"
        ),
        @JsonSubTypes.Type(
                value = InsuranceDecisionEvent.class,
                name = "INSURANCE_DECISION"
        ),
        @JsonSubTypes.Type(
                value = InsuranceSettledEvent.class,
                name = "INSURANCE_SETTLED"
        )
})
public sealed interface GameEvent permits
        BetPlacedEvent,
        PhaseChangedEvent,
        PlayerActionEvent,
        HandSettledEvent,
        InsuranceDecisionEvent,
        InsuranceSettledEvent {
}