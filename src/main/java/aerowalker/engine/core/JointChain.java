package aerowalker.engine.core;
import aerowalker.legs.FixedOffsetChain;


import java.util.Arrays;

public final class JointChain implements aerowalker.legs.FixedOffsetChain {
   private final double[][] restPos;
   private final double[][] restAxis;
   private final double[] restFoot;
   private final double[] lo;
   private final double[] hi;
   private final double[] preferred;
   private double[] naturalLo,naturalHi;
   private final double[][] seeds;
   private final boolean[] swivels;
   private final double reach;
   private double lockedReach = Double.NaN;
   private static final double POSTURE_GAIN = 0.12;
   private static final double SWIVEL_LIMIT = Math.toRadians((double)70.0F);
   private static final double HIP_LIMIT = Math.toRadians((double)100.0F);
   private static final double KNEE_OPEN = Math.toRadians((double)10.0F);
   private static final double KNEE_CLOSE = Math.toRadians((double)160.0F);
   private static final double FOOT_GAIN = (double)0.25F;
   private static final double KNEE_PREFERRED = Math.toRadians((double)20.0F);

   public JointChain(double[][] restPos, double[][] restAxis, double[] restFoot, double limit) {
      this(restPos, restAxis, restFoot, uniform(restPos.length, -limit), uniform(restPos.length, limit), new double[restPos.length], new double[][]{new double[restPos.length]}, new boolean[restPos.length]);
   }

   private JointChain(double[][] restPos, double[][] restAxis, double[] restFoot, double[] lo, double[] hi, double[] preferred, double[][] seeds, boolean[] swivels) {
      if (restPos.length != 0 && restPos.length == restAxis.length && lo.length == restPos.length) {
         this.restPos = restPos;
         this.restAxis = new double[restAxis.length][];

         for(int i = 0; i < restAxis.length; ++i) {
            this.restAxis[i] = normalize(restAxis[i]);
         }

         this.restFoot = restFoot;
         this.lo = lo.clone();
         this.hi = hi.clone();
         this.preferred = preferred.clone();
         this.seeds = seeds;
         this.swivels = swivels.clone();
         double r = (double)0.0F;

         for(int i = 0; i < restPos.length; ++i) {
            r += dist(restPos[i], i + 1 < restPos.length ? restPos[i + 1] : restFoot);
         }

         this.reach = r;
      } else {
         throw new IllegalArgumentException("joint count mismatch");
      }
   }

   public static JointChain forArm(JointChain leg, double[] base, int shoulder, double shoulderSign, int elbow, double elbowSign) {
      int n = leg.size();
      double[] lo = new double[n];
      double[] hi = new double[n];
      double[] pref = base.clone();

      for(int i = 0; i < n; ++i) {
         lo[i] = base[i] - Math.toRadians((double)170.0F);
         hi[i] = base[i] + Math.toRadians((double)170.0F);
      }

      if (elbow >= 0 && elbow < n) {
         double s = elbowSign >= (double)0.0F ? (double)1.0F : (double)-1.0F;
         lo[elbow] = s > (double)0.0F ? base[elbow] - 0.05 : base[elbow] - Math.toRadians((double)150.0F);
         hi[elbow] = s > (double)0.0F ? base[elbow] + Math.toRadians((double)150.0F) : base[elbow] + 0.05;
         pref[elbow] = base[elbow] + s * (double)0.5F;
      }

      if (shoulder >= 0 && shoulder < n && shoulderSign != (double)0.0F) {
         pref[shoulder] = base[shoulder] + Math.signum(shoulderSign) * 0.4;
      }

      double[] up = pref.clone();
      double[] down = pref.clone();
      int s0 = shoulder >= 0 && shoulder < n ? shoulder : 0;
      if (n > 0) { up[s0] += 1; down[s0] -= 1; }
      JointChain result = new JointChain(leg.restPos, leg.restAxis, leg.restFoot, lo, hi, pref, new double[][]{pref, up, down}, new boolean[n]);
      result.aw$copyLocks(leg); return result;
   }

   public static JointChain forLeg(double[][] restPos, double[][] restAxis, double[] restFoot, boolean[] swivel, double[] restOffsets) {
      int n = restPos.length;
      double[] lo = new double[n];
      double[] hi = new double[n];
      double[] pref = new double[n];
      double[] straight = new double[n];
      double[] curled = new double[n];
      boolean hip = true;
      int hipIndex = -1;

      for(int i = 0; i < n; ++i) {
         if (swivel[i]) {
            pref[i] = restOffsets[i];
            lo[i] = restOffsets[i] - SWIVEL_LIMIT;
            hi[i] = restOffsets[i] + SWIVEL_LIMIT;
         } else if (hip) {
            hip = false;
            hipIndex = i;
            lo[i] = restOffsets[i] - HIP_LIMIT;
            hi[i] = restOffsets[i] + HIP_LIMIT;
            pref[i] = restOffsets[i];
         } else {
            double[] a = normalize(restAxis[i]);
            double[] u = projectOut(sub(restPos[i], restPos[i - 1]), a);
            double[] w = projectOut(sub(i + 1 < n ? restPos[i + 1] : restFoot, restPos[i]), a);
            double bend = (double)0.0F;
            if (len(u) > 0.3 && len(w) > 0.3) {
               bend = Math.atan2(dot(a, cross(u, w)), dot(u, w));
            }

            double side = Math.abs(bend) > Math.toRadians((double)10.0F) ? Math.signum(bend) : (double)1.0F;
            double t1 = side * -KNEE_OPEN - bend;
            double t2 = side * KNEE_CLOSE - bend;
            lo[i] = Math.min(t1, t2);
            hi[i] = Math.max(t1, t2);
            pref[i] = side * bend < KNEE_PREFERRED ? side * KNEE_PREFERRED - bend : (double)0.0F;
            if (restOffsets[i] != (double)0.0F) {
               pref[i] = restOffsets[i];
               lo[i] = Math.min(lo[i], restOffsets[i]);
               hi[i] = Math.max(hi[i], restOffsets[i]);
            }

            straight[i] = side * Math.toRadians((double)3.0F) - bend;
            curled[i] = side * Math.max(Math.toRadians((double)45.0F), side * bend) - bend;
         }
      }

      double[] swungA = pref.clone();
      double[] swungB = pref.clone();
      if (hipIndex >= 0) {
         swungA[hipIndex] = (double)1.0F;
         swungB[hipIndex] = (double)-1.0F;
      }

      return new JointChain(restPos, restAxis, restFoot, lo, hi, pref, new double[][]{pref, straight, curled, swungA, swungB}, swivel);
   }

   public double swivelUse(double[] angles) {
      double use = (double)0.0F;

      for(int i = 0; i < angles.length && i < this.swivels.length; ++i) {
         if (this.swivels[i]) {
            double d = angles[i] - this.preferred[i];
            double room = d >= (double)0.0F ? this.hi[i] - this.preferred[i] : this.preferred[i] - this.lo[i];
            if (room > 1.0E-6) {
               use = Math.max(use, Math.abs(d) / room);
            }
         }
      }

      return use;
   }

   public double[] preferred() {
      return this.preferred.clone();
   }

   private static double[] uniform(int n, double limit) {
      double[] l = new double[n];
      Arrays.fill(l, limit);
      return l;
   }

   public int size() {
      return this.restPos.length;
   }

   public double[] restPos(int i) {
      return this.restPos[i].clone();
   }

   public double[] restAxis(int i) {
      return this.restAxis[i].clone();
   }

   public double[] restFoot() {
      return this.restFoot.clone();
   }

   public double reach() {
      return this.reach;
   }

   public void setJointAxis(int index,double[] axis) {
      if(index<0||index>=size()||axis.length!=3||!Double.isFinite(axis[0]+axis[1]+axis[2])||len(axis)<1e-8)return;
      restAxis[index]=normalize(axis); lockedReach=Double.NaN;
   }

   public void lockJoint(int index, double angle) {
      if (index < 0 || index >= size() || !Double.isFinite(angle)) return;
      lo[index] = hi[index] = preferred[index] = angle;
      if(naturalLo!=null){naturalLo[index]=angle;naturalHi[index]=angle;}
      lockedReach = Double.NaN;
      for (double[] seed : seeds) seed[index] = angle;
   }

   private boolean fixed(int i) { return hi[i] - lo[i] < 1e-9; }

   private double[] fixedPose() {
      double[] angles = new double[size()];
      for (int i = 0; i < angles.length; i++) if (fixed(i)) angles[i] = lo[i];
      return angles;
   }

   public double motionReach() {
      if (Double.isFinite(lockedReach)) return lockedReach;
      boolean locked = false;
      for (int i = 0; i < size(); i++) locked |= fixed(i);
      if (!locked) return lockedReach = reach;
      double[][] pts = forward(fixedPose(), null);
      int previous = 0;
      double length = 0;
      for (int i = 1; i < size(); i++) if (!fixed(i)) {
         length += dist(pts[previous], pts[i]);
         previous = i;
      }
      return lockedReach = length + dist(pts[previous], pts[size()]);
   }

   public void refreshLegLimits(double[] offsets) {
      naturalLo=null;naturalHi=null;
      double[][] axes = new double[size()][];
      double[][] pts = forward(fixedPose(), axes);
      int previous = -1;
      boolean hip = true;
      for (int i=0;i<size();i++) {
         if (fixed(i)) continue;
         double rest = offsets[i];
         if (swivels[i]) {
            lo[i]=rest-SWIVEL_LIMIT; hi[i]=rest+SWIVEL_LIMIT; preferred[i]=rest;
            continue;
         }
         if (hip) {
            hip=false; lo[i]=rest-HIP_LIMIT; hi[i]=rest+HIP_LIMIT; preferred[i]=rest;
         } else {
            int next=i+1;
            while(next<size() && fixed(next)) next++;
            double[] a=axes[i], u=projectOut(sub(pts[i],pts[previous]),a), v=projectOut(sub(pts[next],pts[i]),a);
            double bend=len(u)>.3&&len(v)>.3?Math.atan2(dot(a,cross(u,v)),dot(u,v)):0;

            double[] originalAxis=restAxis[i];
            double[] ru=projectOut(sub(restPos[i],restPos[previous]),originalAxis);
            double[] rv=projectOut(sub(next<size()?restPos[next]:restFoot,restPos[i]),originalAxis);
            double original=len(ru)>.3&&len(rv)>.3?Math.atan2(dot(originalAxis,cross(ru,rv)),dot(ru,rv)):0;
            double side=Math.abs(original)>Math.toRadians(10)?Math.signum(original):1;
            double a1=-side*KNEE_OPEN-bend,a2=side*KNEE_CLOSE-bend;
            lo[i]=Math.min(rest,Math.min(a1,a2)); hi[i]=Math.max(rest,Math.max(a1,a2));
            preferred[i]=rest!=0?rest:(side*bend<KNEE_PREFERRED?side*KNEE_PREFERRED-bend:0);
         }
         previous=i;
      }
      for (double[] seed:seeds) for(int i=0;i<size();i++) seed[i]=Math.max(lo[i],Math.min(hi[i],seed[i]));
   }

   public void constrain(double[] angles) { applyLimits(angles); }
   public void configureLimits(double[] min,double[] max) {
      if(naturalLo==null){naturalLo=lo.clone();naturalHi=hi.clone();}
      for(int i=0;i<size();i++) {
         if(fixed(i)&&naturalHi[i]-naturalLo[i]<1e-9 || aw$fixedMask.get(i))continue;
         double l=Math.max(naturalLo[i],min[i]),h=Math.min(naturalHi[i],max[i]);
         if(l>h){l=min[i];h=max[i];}
         lo[i]=l;hi[i]=h;
      }
   }
   private void applyLimits(double[] angles) {
      for (int i = 0; i < angles.length; i++)
         angles[i] = Math.max(lo[i], Math.min(hi[i], Double.isFinite(angles[i]) ? angles[i] : preferred[i]));
   }

   public double[][] forward(double[] angles, double[][] axesOut) {
      int n = this.size();
      double[][] pts = new double[n + 1][];
      double[][] axes = new double[n][];

      for(int i = 0; i < n; ++i) {
         pts[i] = this.restPos[i].clone();
         axes[i] = this.restAxis[i].clone();
      }

      pts[n] = this.restFoot.clone();

      for(int i = 0; i < n; ++i) {
         double a = angles[i];
         if (a != (double)0.0F) {
            double[] pivot = pts[i];
            double[] axis = axes[i];
            double cos = Math.cos(a), sin = Math.sin(a);

            for(int j = i + 1; j <= n; ++j) {
               pts[j] = rotateAbout(pts[j], pivot, axis, cos, sin);
            }

            for(int j = i + 1; j < n; ++j) {
               axes[j] = rotate(axes[j], axis, cos, sin);
            }
         }
      }

      if (axesOut != null) {
         System.arraycopy(axes, 0, axesOut, 0, n);
      }

      return pts;
   }

   public double[] pointAt(int k, double[] restPoint, double[] angles) {
      int n = this.size();
      double[][] pts = new double[n][];
      double[][] axes = new double[n][];

      for(int i = 0; i < n; ++i) {
         pts[i] = this.restPos[i].clone();
         axes[i] = this.restAxis[i].clone();
      }

      double[] p = restPoint.clone();

      for(int i = 0; i <= k && i < n; ++i) {
         double a = angles[i];
         if (a != (double)0.0F) {
            double cos = Math.cos(a), sin = Math.sin(a);
            for(int j = i + 1; j < n; ++j) {
               pts[j] = rotateAbout(pts[j], pts[i], axes[i], cos, sin);
               axes[j] = rotate(axes[j], axes[i], cos, sin);
            }

            p = rotateAbout(p, pts[i], axes[i], cos, sin);
         }
      }

      return p;
   }

   public double reachTo(int k, double[] restPoint) {
      double r = (double)0.0F;

      for(int i = 0; i < k && i + 1 < this.size(); ++i) {
         r += dist(this.restPos[i], this.restPos[i + 1]);
      }

      return r + dist(this.restPos[Math.min(k, this.size() - 1)], restPoint);
   }

   public double solvePoint(int k, double[] restPoint, double[] target, double[] angles, int iterations) {
      aw$clampFixed(angles);

      applyLimits(angles);
      int m = Math.min(k + 1, this.size());
      double[][] axes = new double[this.size()][];
      double[][] jac = new double[m][];
      double lambda2 = 0.0225;

      for(int it = 0; it < iterations; ++it) {
         double[][] pts = this.forward(angles, axes);
         double[] p = this.pointAt(k, restPoint, angles);
         double[] e = sub(target, p);
         if (len(e) < 1.0E-5) {
            break;
         }

         for(int i = 0; i < m; ++i) {
            jac[i] = fixed(i) ? new double[3] : cross(axes[i], sub(p, pts[i]));
         }

         double[][] mat = new double[3][3];

         for(int r = 0; r < 3; ++r) {
            for(int c = 0; c < 3; ++c) {
               double sum = r == c ? 0.0225 : (double)0.0F;

               for(int i = 0; i < m; ++i) {
                  sum += jac[i][r] * jac[i][c];
               }

               mat[r][c] = sum;
            }
         }

         double[] y = solve3(mat, e);
         if (y == null) {
            break;
         }

         for(int i = 0; i < m; ++i) {
            angles[i] = Math.max(this.lo[i], Math.min(this.hi[i], angles[i] + dot(jac[i], y)));
         }
      }

      return dist(this.pointAt(k, restPoint, angles), target);
   }


   public double solvePointContinuous(int k, double[] restPoint, double[] target, double[] angles, int iterations) {
      applyLimits(angles);
      int m=Math.min(k+1,size());
      double[][] axes=new double[size()][];
      double[] trial=angles.clone(), delta=new double[m];
      for(int it=0;it<iterations;it++) {
         double[][] pts=forward(angles,axes);
         double[] p=pointAt(k,restPoint,angles), e=sub(target,p);
         double before=len(e);
         if(before<1e-4) break;
         double[][] jac=new double[m][], mat=new double[3][3];
         for(int i=0;i<m;i++) jac[i]=fixed(i)?new double[3]:cross(axes[i],sub(p,pts[i]));
         for(int r=0;r<3;r++) for(int c=0;c<3;c++) {
            mat[r][c]=r==c?.0025:0;
            for(int i=0;i<m;i++) mat[r][c]+=jac[i][r]*jac[i][c];
         }
         double[] y=solve3(mat,e); if(y==null) break;
         for(int pass=0;pass<m;pass++) {
            boolean removed=false;
            for(int i=0;i<m;i++) {
               double step=dot(jac[i],y);
               if((angles[i]<=lo[i]+1e-7&&step<0)||(angles[i]>=hi[i]-1e-7&&step>0)) {
                  for(int r=0;r<3;r++)for(int c=0;c<3;c++)mat[r][c]-=jac[i][r]*jac[i][c];
                  jac[i]=new double[3];removed=true;
               }
            }
            if(!removed)break;
            double[] next=solve3(mat,e);if(next==null)break;y=next;
         }
         double max=0;
         for(int i=0;i<m;i++){delta[i]=dot(jac[i],y);max=Math.max(max,Math.abs(delta[i]));}
         double blend=Math.min(1,.24/Math.max(1e-9,max)); boolean improved=false;
         for(int attempt=0;attempt<7;attempt++,blend*=.5){
            for(int i=0;i<m;i++)trial[i]=Math.max(lo[i],Math.min(hi[i],angles[i]+delta[i]*blend));
            if(dist(pointAt(k,restPoint,trial),target)<before-1e-8){System.arraycopy(trial,0,angles,0,m);improved=true;break;}
         }
         if(!improved)break;
      }
      return dist(pointAt(k,restPoint,angles),target);
   }

   public double solve(double[] target, double[] angles, int iterations) {
      aw$clampFixed(angles);

      return solveInternal(target,angles,iterations,false);
   }
   private double solveInternal(double[] target,double[] angles,int iterations,boolean continuous) {
      applyLimits(angles);
      int n = this.size();
      double[][] axes = new double[n][];
      double[][] jac = new double[n][];
      double[] restDirection = normalize(sub(restFoot, restPos[n-1]));
      for (int i = 0; i < n; i++) if (fixed(i)) {
         double[][] reference = forward(fixedPose(), null);
         restDirection = normalize(sub(reference[n], reference[n-1]));
         break;
      }
      double lambda2 = 0.0225;

      for(int it = 0; it < iterations; ++it) {
         double[][] pts = this.forward(angles, axes);
         double[] e = sub(target, pts[n]);
         if (len(e) < 1.0E-5) {
            break;
         }

         for(int i = 0; i < n; ++i) {
            jac[i] = fixed(i) ? new double[3] : cross(axes[i], sub(pts[n], pts[i]));
         }

         double[][] m = new double[3][3];

         for(int r = 0; r < 3; ++r) {
            for(int c = 0; c < 3; ++c) {
               double s = r == c ? (continuous ? .0025 : .0225) : (double)0.0F;

               for(int i = 0; i < n; ++i) {
                  s += jac[i][r] * jac[i][c];
               }

               m[r][c] = s;
            }
         }

         double[] y = solve3(m, e);
         if (y == null) {
            break;
         }

         double[] jz = new double[3];
         double[] z = new double[n];
         double[] d = normalize(sub(pts[n], pts[n - 1]));
         double[] dRest = restDirection;
         double[] dErr = sub(dRest, d);

         for(int i = 0; i < n; ++i) {
            if (fixed(i)) continue;
            z[i] = 0.12 * (this.preferred[i] - angles[i]);
            if (n >= 3) {
               z[i] += (double)0.25F * dot(dErr, cross(axes[i], d));
            }

            for(int r = 0; r < 3; ++r) {
               jz[r] += jac[i][r] * z[i];
            }
         }

         double[] mjz = solve3(m, jz);

         if (continuous) {
            double[] change=new double[n], trial=angles.clone();
            double max=0, before=len(e);
            for(int i=0;i<n;i++) {
               double nullSpace=z[i]-(mjz==null?0:dot(jac[i],mjz));
               change[i]=fixed(i)?0:dot(jac[i],y)+.35*nullSpace;
               max=Math.max(max,Math.abs(change[i]));
            }
            double blend=Math.min(1,.22/Math.max(1e-9,max));
            boolean improved=false;
            for(int attempt=0;attempt<6;attempt++,blend*=.5) {
               for(int i=0;i<n;i++)trial[i]=Math.max(lo[i],Math.min(hi[i],angles[i]+change[i]*blend));
               double error=dist(forward(trial,null)[n],target);
               if(error<before-1e-7) {System.arraycopy(trial,0,angles,0,n);improved=true;break;}
            }
            if(!improved)break;
         } else for(int i = 0; i < n; ++i) {
            double nullSpace = z[i] - (mjz == null ? (double)0.0F : dot(jac[i], mjz));
            angles[i] = Math.max(this.lo[i], Math.min(this.hi[i], angles[i] + dot(jac[i], y) + nullSpace));
         }
      }

      return dist(this.forward(angles, (double[][])null)[n], target);
   }

   private static double[] solve3(double[][] m, double[] b) {
      double a = m[0][0];
      double bb = m[0][1];
      double c = m[0][2];
      double d = m[1][0];
      double e = m[1][1];
      double f = m[1][2];
      double g = m[2][0];
      double h = m[2][1];
      double i = m[2][2];
      double det = a * (e * i - f * h) - bb * (d * i - f * g) + c * (d * h - e * g);
      return Math.abs(det) < 1.0E-12 ? null : new double[]{((e * i - f * h) * b[0] + (c * h - bb * i) * b[1] + (bb * f - c * e) * b[2]) / det, ((f * g - d * i) * b[0] + (a * i - c * g) * b[1] + (c * d - a * f) * b[2]) / det, ((d * h - e * g) * b[0] + (bb * g - a * h) * b[1] + (a * e - bb * d) * b[2]) / det};
   }

   public boolean reachable(double[] target, double[] warmAngles, double tolerance) {
      if (dist(this.restPos[0], target) > this.motionReach() + tolerance) {
         return false;
      } else {
         double[] a = warmAngles.clone();
         return this.solveRobust(target, a, 16, tolerance) <= tolerance;
      }
   }


   public double solveContinuous(double[] target, double[] angles, int iterations, double tolerance) {
      return solveContact(size()-1, restFoot, target, angles, iterations, tolerance, null);
   }


   public double solveContact(int k, double[] point, double[] target, double[] angles,
                              int iterations, double tolerance, double[] stanceReference) {
         double[] prior=angles.clone(); applyLimits(prior);
         double[] best=prior.clone();
         double bestError=solvePointContinuous(k,point,target,best,iterations);
         if(bestError>tolerance) {
            for(double[] start:seeds) {
               double[] candidate=start.clone();
               double error=solvePointContinuous(k,point,target,candidate,iterations*2);

               boolean accurate=error<=tolerance, bestAccurate=bestError<=tolerance;
               if((accurate&&!bestAccurate) || (!accurate&&!bestAccurate&&error<bestError-1e-5)
                     || (accurate&&bestAccurate&&poseDistance(prior,candidate)<poseDistance(prior,best))) {
                  best=candidate;bestError=error;
               }
               if(bestError<=tolerance && poseDistance(prior,best)<.20)break;
            }
         }
         System.arraycopy(best,0,angles,0,angles.length);
         return bestError;

   }
   private static double poseDistance(double[] a,double[] b) {
      double total=0;
      for(int i=0;i<a.length;i++){double d=a[i]-b[i];total+=d*d;}
      return Math.sqrt(total);
   }

   public double solveRobust(double[] target, double[] angles, int iterations, double tolerance) {
      double[] warm = angles.clone();
      double errWarm = this.solve(target, warm, iterations);
      if (errWarm <= tolerance) {
         System.arraycopy(warm, 0, angles, 0, angles.length);
         return errWarm;
      } else {
         double[] best = warm;
         double bestErr = errWarm;

         for(double[] start : this.seeds) {
            double[] seed = start.clone();
            double err = this.solve(target, seed, iterations * 2);
            if (err < bestErr - 0.03) {
               best = seed;
               bestErr = err;
            }

            if (bestErr <= tolerance) {
               break;
            }
         }

         System.arraycopy(best, 0, angles, 0, angles.length);
         return bestErr;
      }
   }

   static double[] rotateAbout(double[] p, double[] pivot, double[] axis, double angle) {
      return rotateAbout(p, pivot, axis, Math.cos(angle), Math.sin(angle));
   }

   private static double[] rotateAbout(double[] p, double[] pivot, double[] axis, double cos, double sin) {
      double[] r = rotate(p[0] - pivot[0], p[1] - pivot[1], p[2] - pivot[2], axis, cos, sin);
      r[0] += pivot[0];
      r[1] += pivot[1];
      r[2] += pivot[2];
      return r;
   }

   static double[] rotate(double[] v, double[] axis, double angle) {
      return rotate(v, axis, Math.cos(angle), Math.sin(angle));
   }

   private static double[] rotate(double[] v, double[] axis, double cos, double sin) {
      return rotate(v[0], v[1], v[2], axis, cos, sin);
   }

   private static double[] rotate(double x, double y, double z, double[] k, double c, double s) {
      double d = k[0] * x + k[1] * y + k[2] * z;
      double t = 1.0 - c;
      return new double[]{
         x * c + (k[1] * z - k[2] * y) * s + k[0] * d * t,
         y * c + (k[2] * x - k[0] * z) * s + k[1] * d * t,
         z * c + (k[0] * y - k[1] * x) * s + k[2] * d * t
      };
   }

   static double[] projectOut(double[] v, double[] axis) {
      double d = dot(v, axis);
      return new double[]{v[0] - axis[0] * d, v[1] - axis[1] * d, v[2] - axis[2] * d};
   }

   static double[] sub(double[] a, double[] b) {
      return new double[]{a[0] - b[0], a[1] - b[1], a[2] - b[2]};
   }

   static double[] cross(double[] a, double[] b) {
      return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
   }

   static double dot(double[] a, double[] b) {
      return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
   }

   static double len(double[] a) {
      return Math.sqrt(dot(a, a));
   }

   public static double dist(double[] a, double[] b) {
      double x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2];
      return Math.sqrt(x * x + y * y + z * z);
   }

   static double[] normalize(double[] a) {
      double l = len(a);
      return new double[]{a[0] / l, a[1] / l, a[2] / l};
   }

 private java.util.BitSet aw$fixedMask=new java.util.BitSet();
 public void aw$lock(int i,double angle){if(i<0||i>=lo.length||!Double.isFinite(angle))return;aw$fixedMask.set(i);lockJoint(i,angle);}
 public java.util.BitSet aw$mask(){return aw$fixedMask;}
 public double aw$angle(int i){return preferred[i];}
 public double aw$min(int i){return lo[i];}
 public double aw$max(int i){return hi[i];}
 public void aw$copyLocks(FixedOffsetChain from){for(int i=0;i<lo.length;i++)if(from.aw$mask().get(i))aw$lock(i,from.aw$angle(i));}

 public void aw$axis(int i,double[] axis){setJointAxis(i,axis);}
 private void aw$clampFixed(double[] angles){if(aw$fixedMask.isEmpty())return;for(int i=0;i<angles.length&&i<lo.length;i++)if(aw$fixedMask.get(i))angles[i]=preferred[i];}
}
