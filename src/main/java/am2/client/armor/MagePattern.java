package am2.client.armor;

/** Baked in ModelBiped pixels, measured from the named joint. Z is negative at the front.
 * Each item owns only its own panels. No skin or player-shaped mesh is included. */
final class MagePattern {
    static final int HEAD=0, BODY=1, RIGHT=2, LEFT=3, RLEG=4, LLEG=5,
        COWL=6, BACK=7, HEM=8, BOOK=9, COUNT=10;
    static final int STITCH=-1, STONE=-2;
    private static final int CHESTNUT=0x875034, TOBACCO=0xad6942, UMBER=0x60382c,
        INK=0x211e29, LEATHER=0x4a2c25, SADDLE=0x72412b, EDGE=0xd68e48,
        BRASS=0xe6ae57, SUN=0xffdc8c, LINEN=0xffe1ae, JADE=0x206068, DARK=0x133a48;
    private final MageMesh mesh;

    MagePattern(MageMesh mesh, int slot) {
        this.mesh=mesh;
        switch(slot) {
            case 0: hood(); break;
            case 1: coat(); break;
            case 2: trousers(); break;
            case 3: boots(); break;
            default: throw new IllegalArgumentException("Mage slot "+slot);
        }
    }

    private void box(int bone,double x,double y,double z,double w,double h,double d,int color) {
        mesh.add(bone,x,y,z,w,h,d,0,color);
    }

    private void tilt(int bone,double x,double y,double z,double w,double h,double d,double angle,int color) {
        mesh.add(bone,x,y,z,w,h,d,angle,color);
    }

    private void pin(int bone,double x,double y,double z,double size) {
        tilt(bone,x,y,z,size,size,.26,.7854,LEATHER);
        tilt(bone,x,y,z-.15,size*.83,size*.83,.19,.7854,BRASS);
        tilt(bone,x,y,z-.29,size*.57,size*.57,.17,.7854,STONE);
        box(bone,x-.09*size,y-.16*size,z-.405,.18*size,.16*size,.08,LINEN);
    }

    private void hood() {
        // Recessed opening leaves the player's own face, including its second layer, visible.
        box(HEAD,0,-4.06,4.57,9.72,9.15,1.02,UMBER);
        box(HEAD,0,-8.74,0,10.12,1.18,10.16,CHESTNUT);
        box(HEAD,0,-9.52,.36,8.41,.62,8.74,TOBACCO);
        box(HEAD,0,-9.91,1.04,5.58,.31,6.09,CHESTNUT);
        for(int s=-1;s<=1;s+=2) {
            box(HEAD,s*4.69,-4.07,0,1.12,8.94,9.61,CHESTNUT);
            box(HEAD,s*4.43,-3.62,-4.66,1.16,8.34,1.05,DARK);
            box(HEAD,s*4.98,-3.51,-4.93,.87,8.15,.65,TOBACCO);
            box(HEAD,s*4.58,-3.57,-5.36,.21,8.13,.14,EDGE);
            tilt(HEAD,s*2.51,-7.61,-5.06,5.78,1.39,1.02,.24*s,UMBER);
            tilt(HEAD,s*2.37,-7.52,-5.58,5.04,.26,.14,.24*s,BRASS);
            box(HEAD,s*5.25,-5.12,.45,.33,4.56,6.82,UMBER);
            box(HEAD,s*5.28,-2.49,.05,.51,1.56,7.49,CHESTNUT);
            box(HEAD,s*5.51,-3.17,-.32,.22,.34,7.49,EDGE);
            for(int j=0;j<3;j++)
                box(HEAD,s*5.43,-5.64+j*.51,-1.41+j*.57,.3,.44,.45,STITCH);
        }
        pin(HEAD,0,-7.92,-5.66,1.49);
        box(COWL,0,.28,1.25,7.47,1.83,3.36,CHESTNUT);
        box(COWL,0,.88,3.21,5.32,1.84,1.95,UMBER);
        box(COWL,0,1.64,4.34,3.62,1.69,1.16,CHESTNUT);
        box(COWL,0,2.32,5.09,2.28,1.42,.93,TOBACCO);
        box(COWL,0,3.24,5.29,1.5,.63,.89,BRASS);
        box(COWL,0,4.29,5.36,.77,1.54,.68,JADE);
    }

    private void coat() {
        box(BODY,0,5.75,0,8.74,12.22,4.92,UMBER);
        box(BODY,0,5.24,-2.47,5.4,10.27,.36,DARK);
        box(BODY,0,4.21,-2.71,2.76,8.81,.25,JADE);
        box(BODY,0,1.42,-2.93,3.92,2.81,.31,LINEN);
        for(int s=-1;s<=1;s+=2) {
            box(BODY,s*3.26,5.69,-2.51,2.44,11.74,.65,CHESTNUT);
            box(BODY,s*2.11,5.59,-2.96,.41,10.14,.21,EDGE);
            box(BODY,s*1.71,5.49,-2.88,.23,10.43,.15,STITCH);
            tilt(BODY,s*2.32,1.24,-3.21,5.49,1.71,.72,-s*.39,JADE);
            tilt(BODY,s*2.29,2.11,-3.49,5.18,.23,.31,-s*.39,BRASS);
            // The split back has a short yoke that hides the moving seam.
            box(BODY,s*2.29,1.79,2.96,4.63,4.36,1.29,CHESTNUT);
            int arm=s<0?RIGHT:LEFT;
            double a=s*.98;
            box(arm,a,2.19,0,4.57,8.83,4.79,CHESTNUT);
            box(arm,a,-.96,0,5.08,3.31,5.18,TOBACCO);
            box(arm,a,.46,0,5.17,.49,5.28,UMBER);
            box(arm,a,.73,0,5.2,.21,5.29,EDGE);
            box(arm,a,4.42,0,4.93,4.58,5.04,UMBER);
            box(arm,a,5.86,0,5.44,3.41,5.53,DARK);
            box(arm,a,5.69,0,5.53,2.32,5.64,JADE);
            for(int i=-1;i<=1;i+=2)
                box(arm,a,5.69+1.27*i,0,5.65,.28,5.75,BRASS);
            for(int j=-1;j<=1;j++) {
                tilt(arm,a+1.38*j,5.69,-2.86,.65,.65,.19,.785,STITCH);
                box(arm,a+s*2.83,5.69,1.38*j,.23,.62,.62,STITCH);
            }
            box(arm,a,7.58,0,4.58,.64,4.72,LINEN);
            pin(arm,a,-.74,-2.68,1.14);
        }
        pin(BODY,0,2.64,-3.63,1.86);
        for(int i=0;i<3;i++) box(BODY,0,4.57+i*1.36,-2.96,.49,.49,.34,BRASS);
        box(BODY,0,9.73,0,9.28,1.8,6.34,LEATHER);
        box(BODY,0,9.67,-3.28,9.32,.84,.24,SADDLE);
        box(BODY,0,9.67,-3.57,2.16,1.76,.41,BRASS);
        box(BODY,0,9.67,-3.84,1.4,1.03,.29,LEATHER);
        box(BODY,.56,9.68,-4,.91,.26,.19,SUN);
        // A brass-bound field journal, a rolled map and a stoppered ink flask.
        box(BOOK,0,1.71,0,2.92,3.74,1.02,LEATHER);
        box(BOOK,.12,1.73,-.32,2.56,3.44,.73,LINEN);
        box(BOOK,0,1.72,-.79,2.96,3.72,.29,0x78352c);
        box(BOOK,-1.21,1.73,-.59,.57,3.82,1.08,UMBER);
        for(int s=-1;s<=1;s+=2) box(BOOK,-1.21,1.74+1.16*s,-.63,.64,.43,1.24,BRASS);
        pin(BOOK,.19,1.74,-.94,1.11);
        tilt(BODY,3.48,10.13,-3.74,1.13,3.73,1.12,.21,LINEN);
        tilt(BODY,3.48,10.13,-3.79,1.28,.76,1.28,.21,SADDLE);
        box(BODY,1.98,11.07,-3.91,1.36,1.53,1.08,DARK);
        box(BODY,1.98,11.08,-4.47,.94,.9,.16,STONE);
        box(BODY,1.98,10.04,-3.91,.67,.64,.71,EDGE);
        box(BODY,1.98,9.66,-3.91,.89,.36,.79,BRASS);
        for(int s=-1;s<=1;s+=2) {
            box(BACK,s*2.36,3.64,0,4.76,7.61,.7,CHESTNUT);
            box(BACK,s*4.39,3.64,.36,.69,7.66,.31,EDGE);
            box(HEM,s*2.51,4.32,0,5.01,8.94,.76,UMBER);
            box(HEM,s*3.44,4.18,.37,2.11,8.69,.28,CHESTNUT);
            box(HEM,s*4.61,4.39,.45,.74,8.91,.27,EDGE);
            box(HEM,s*2.64,8.72,0,4.79,.66,.98,BRASS);
            tilt(HEM,s*1.28,2.72,.56,.37,3.83,.22,s*.68,STITCH);
        }
        box(BACK,0,3.65,.38,3.87,7.61,.34,DARK);
        box(HEM,0,1.56,.39,3.82,3.71,.29,DARK);
        tilt(BACK,0,3.61,.78,2.44,2.44,.26,.785,LEATHER);
        // The brooch faces outwards on the back too.
        tilt(BACK,0,3.61,.99,1.96,1.96,.17,.785,BRASS);
        tilt(BACK,0,3.61,1.13,1.32,1.32,.16,.785,STONE);
        for(int i=0;i<3;i++) box(BACK,0,5.54+i*.73,.81,.27,.47,.22,STITCH);
    }

    private void trousers() {
        box(BODY,0,11.63,0,8.61,1.63,5.08,DARK);
        for(int s=-1;s<=1;s+=2) {
            int leg=s<0?RLEG:LLEG;
            box(leg,s*.13,3.88,0,4.29,8.27,4.53,INK);
            box(leg,s*.28,2.85,0,4.54,6.73,5.18,UMBER);
            box(leg,s*.38,3.21,-2.62,4.07,6.46,.46,CHESTNUT);
            box(leg,s*1.75,3.13,-2.93,.61,6.31,.22,TOBACCO);
            box(leg,s*.39,6.46,-2.62,4.11,.44,.65,EDGE);
            box(leg,-s*1.56,3.21,-2.95,.29,6.62,.23,BRASS);
            tilt(leg,s*.22,4.91,-2.97,.72,.72,.18,.785,STITCH);
        }
    }

    private void boots() {
        for(int s=-1;s<=1;s+=2) {
            int leg=s<0?RLEG:LLEG;
            box(leg,s*.14,9.24,0,4.29,5.26,4.83,LEATHER);
            box(leg,s*.22,7.14,0,4.53,1.33,5.12,SADDLE);
            box(leg,s*.22,6.63,0,4.57,.31,5.16,EDGE);
            box(leg,s*.18,10.79,-.49,4.42,1.86,5.89,SADDLE);
            box(leg,s*.18,11.76,-.51,4.46,.61,5.96,INK);
            box(leg,s*.17,9.18,-2.47,4.38,.74,.31,UMBER);
            box(leg,s*.91,9.17,-2.74,.91,.82,.28,BRASS);
            box(leg,s*.91,9.17,-2.94,.47,.39,.21,STITCH);
        }
    }
}
