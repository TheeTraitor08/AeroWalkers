package aerowalker.engine.walker;


public final class AssemblyBudget {
    private final int blocks, limbs, joints;
    private long work;

    public AssemblyBudget(int blocks, int limbs, int joints) {
        this.blocks = blocks;
        this.limbs = limbs;
        this.joints = joints;
        work = Math.max(1024L, 32L * blocks);
    }

    public void block(int alreadySelected, int scanning) {
        if ((long) alreadySelected + scanning > blocks)
            throw new Rejected("Block limit exceeded (" + blocks + " total). Disconnect attached structures or change Assembly settings.");
        if (--work < 0)
            throw new Rejected("Assembly search is too complex. Separate overlapping branches with Honey Glue.");
    }

    public void limbs(int count) {
        if (count > limbs) throw new Rejected("Limb limit exceeded (" + limbs + ", including arms).");
    }

    public void joints(int count) {
        if (count > joints) throw new Rejected("Joint limit exceeded (" + joints + " per limb).");
    }

    public static final class Rejected extends RuntimeException {
        public Rejected(String message) { super(message); }
    }
}
