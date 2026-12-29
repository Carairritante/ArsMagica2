package am2.client.armor;

import java.util.ArrayList;
import java.util.List;
import static am2.client.armor.MagePattern.*;
import static java.lang.Math.*;

/** Static corners are baked once per item. Only bone matrices and the luminous thread change. */
final class MageMesh {
    interface Sink {
        void tint(int color, double shade);
        void vertex(double x, double y, double z, int corner);
    }

    static final class Joint {
        private final double[] m = new double[12];

        void set(double x,double y,double z,double rx,double ry,double rz) {
            double sx=sin(rx), sy=sin(ry), sz=sin(rz), cx=cos(rx), cy=cos(ry), cz=cos(rz);
            m[0]=cz*cy; m[1]=cz*sy*sx-sz*cx; m[2]=cz*sy*cx+sz*sx; m[3]=x;
            m[4]=sz*cy; m[5]=sz*sy*sx+cz*cx; m[6]=sz*sy*cx-cz*sx; m[7]=y;
            m[8]=-sy; m[9]=cy*sx; m[10]=cy*cx; m[11]=z;
        }

        double at(int row,double x,double y,double z) {
            return m[row]*x+m[row+1]*y+m[row+2]*z+m[row+3];
        }

        void attach(Joint parent,double x,double y,double z,double angle) {
            double c=cos(angle), s=sin(angle);
            for(int i=0;i<12;i+=4) {
                m[i]=parent.m[i];
                m[i+1]=c*parent.m[i+1]+s*parent.m[i+2];
                m[i+2]=c*parent.m[i+2]-s*parent.m[i+1];
                m[i+3]=parent.at(i,x,y,z);
            }
        }
    }

    private static final int[][] SIDES={{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
    private static final double[] SHADE={.81,.80,1.10,.61,1.0,.91};

    private static final class Panel {
        final int bone, color;
        final double[] corners=new double[24];

        Panel(int bone,double x,double y,double z,double w,double h,double d,double roll,int color) {
            this.bone=bone;
            this.color=color;
            double c=cos(roll), s=sin(roll);
            for(int i=0;i<8;i++) {
                double u=(i%2==0?-.5:.5)*w, v=((i&2)==0?-.5:.5)*h;
                corners[i*3]=x+u*c-v*s;
                corners[i*3+1]=y+u*s+v*c;
                corners[i*3+2]=z+((i&4)==0?-.5:.5)*d;
            }
        }
    }

    final Joint[] joint=new Joint[COUNT];
    private final List<Panel> fabric=new ArrayList<Panel>(), trim=new ArrayList<Panel>();
    private final double[] points=new double[24];
    private final int slot;

    MageMesh(int slot) {
        this.slot=slot;
        for(int i=0;i<COUNT;i++) joint[i]=new Joint();
        new MagePattern(this,slot);
    }

    void add(int bone,double x,double y,double z,double w,double h,double d,double roll,int rgb) {
        (rgb<0?trim:fabric).add(new Panel(bone,x,y,z,w,h,d,roll,rgb));
    }

    void drape(double age,double gait,double swing,boolean sneak,boolean seated,double cast) {
        double walk=min(1,max(0,swing));
        if(slot==0) {
            joint[COWL].attach(joint[HEAD],0,-8.31,3.25,.05*sin(age*.105)+.12*walk*cos(gait*.666));
        } else if(slot==1) {
            // Local +Y points down. Cancel the torso's forward pitch on crouch.
            double trail=.115+.54*walk+.095*cast+.034*sin(age*.099)+.036*walk*sin(gait*1.332);
            joint[BACK].attach(joint[BODY],0,3.72,3.37,trail-(sneak?.37:0)+(seated?.34:0));
            joint[HEM].attach(joint[BACK],0,7.34,0,.055+.065*sin(age*.102-1.2)+.083*walk*sin(gait*1.332-1));
            joint[BOOK].attach(joint[BODY],-3.12,9.59,-3.68,-.14-.57*walk+.066*walk*sin(gait*.666)-(seated?1.05:0));
        }
    }

    void draw(Sink sink,boolean luminous,int accent,double cast) {
        List<Panel> list=luminous?trim:fabric;
        for(int p=0;p<list.size();p++) {
            Panel panel=list.get(p);
            Joint frame=joint[panel.bone];
            for(int i=0;i<24;i+=3) {
                double x=panel.corners[i], y=panel.corners[i+1], z=panel.corners[i+2];
                for(int row=0;row<3;row++) points[i+row]=frame.at(4*row,x,y,z);
            }
            int rgb=panel.color;
            if(rgb==STONE) rgb=accent;
            if(rgb==STITCH) rgb=blend(0xc58d4d,accent,cast);
            for(int face=0;face<6;face++) {
                sink.tint(rgb,SHADE[face]*(luminous?1+.15*cast:1));
                for(int j=0;j<4;j++) {
                    int i=SIDES[face][j]*3;
                    sink.vertex(points[i],points[i+1],points[i+2],j);
                }
            }
        }
    }

    private static int blend(int a,int b,double amount) {
        int rgb=0;
        for(int sh=0;sh<=16;sh+=8)
            rgb|=((int)(((a>>sh)&255)*(1-amount)+((b>>sh)&255)*amount))<<sh;
        return rgb;
    }
}
