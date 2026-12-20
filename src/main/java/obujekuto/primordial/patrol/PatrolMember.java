package obujekuto.primordial.patrol;

/**
 * A mob that can join a patrol, from patrol_members.json: its draw weight, the most one patrol may have (0 = no cap),
 * and the lowest danger and patrol size (captain included) it joins at.
 */
public record PatrolMember(int weight, int max, double fromDanger, int fromSize) {
}
