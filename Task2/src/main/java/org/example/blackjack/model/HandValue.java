package org.example.blackjack.model;

/**
 * Результат оценки руки.
 *
 * @param total общее количество очков
 * @param soft является ли рука мягкой
 */
public record HandValue(int total, boolean soft) {

    /**
     * Создает результат оценки руки.
     *
     * @param total общее количество очков
     * @param soft является ли рука мягкой
     * @throws IllegalArgumentException если количество очков отрицательное или мягкая рука имеет меньше 11 или больше 21 очка
     */
    public HandValue {
        if (total < 0) {
            throw new IllegalArgumentException("total must be non-negative");
        }
        if (soft && (total < 11 || total > 21)) {
            throw new IllegalArgumentException("soft hand total must be between 11 and 21");
        }
    }
}