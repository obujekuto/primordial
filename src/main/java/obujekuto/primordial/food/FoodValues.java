package obujekuto.primordial.food;

/** What one food restores: hunger points, saturation points and seconds of Regeneration I. From food.json (the Food sheet). */
public record FoodValues(int nutrition, double saturation, int regenSeconds) {
}
