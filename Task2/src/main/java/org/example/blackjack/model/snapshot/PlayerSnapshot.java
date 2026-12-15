package org.example.blackjack.model.snapshot;

import org.example.blackjack.model.Money;
import org.example.blackjack.model.PlayerId;

/**
 * Снимок состояния игрока.
 *
 * @param id идентификатор игрока
 * @param name имя игрока
 * @param balance баланс игрока
 */
public record PlayerSnapshot(PlayerId id, String name, Money balance) {

    /**
     * Создает снимок состояния игрока.
     *
     * @param id идентификатор игрока
     * @param name имя игрока
     * @param balance баланс игрока
     * @throws IllegalArgumentException если один из параметров null или имя состоит только из пробелов либо пустое
     */
    public PlayerSnapshot {
        if (id == null) {
            throw new IllegalArgumentException("id must not be null");
        }
        if (name == null) {
            throw new IllegalArgumentException("name must not be null");
        }
        if (name.isBlank()) {
            throw new IllegalArgumentException("name must not be blank");
        }
        if (balance == null) {
            throw new IllegalArgumentException("balance must not be null");
        }
    }
}