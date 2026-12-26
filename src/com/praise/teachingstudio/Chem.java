package com.praise.teachingstudio;
import java.util.*;
// Chemical formula parser, molar mass, percentage composition and a verified equation balancer.
// The balancer only reports success after re-counting atoms (and charge) on both sides.
class Chem{
 static class Formula{LinkedHashMap<String,Integer> atoms=new LinkedHashMap<>();int charge=0;String error=null;
  double molarMass(){double m=0;for(Map.Entry<String,Integer> e:atoms.entrySet()){double a=Data.atomicMass(e.getKey());if(Double.isNaN(a))return Double.NaN;m+=a*e.getValue();}return m;}
 }
 static Formula parseFormula(String s){
  Formula f=new Formula();if(s==null||s.trim().isEmpty()){f.error="Empty formula";return f;}
  s=s.trim().replace(" ","");
  // charge suffix: ^2-, 2+, +, -, Fe3+ style at end (only if preceded by ^ or species-level)
  int caret=s.indexOf('^');
  if(caret>=0){String ch=s.substring(caret+1);s=s.substring(0,caret);f.charge=parseCharge(ch);}
  else if(s.endsWith("+")||s.endsWith("-")){
   int i=s.length()-1;char sign=s.charAt(i);int j=i-1;while(j>=0&&Character.isDigit(s.charAt(j)))j--;
   // treat trailing digits+sign as charge only when what precedes is a letter or )
   if(j>=0&&(Character.isLetter(s.charAt(j))||s.charAt(j)==')')){
    String num=s.substring(j+1,i);f.charge=(num.isEmpty()?1:Integer.parseInt(num))*(sign=='+'?1:-1);s=s.substring(0,j+1);}
  }
  // state symbol
  for(String st:new String[]{"(aq)","(s)","(l)","(g)"})if(s.endsWith(st))s=s.substring(0,s.length()-st.length());
  // hydrate parts split on middle dot or '.' between formula parts (CuSO4.5H2O)
  String[] parts=s.split("[·•.]");
  for(String part:parts){
   if(part.isEmpty())continue;
   int i=0,mult=1;
   while(i<part.length()&&Character.isDigit(part.charAt(i)))i++;
   if(i>0){mult=Integer.parseInt(part.substring(0,i));part=part.substring(i);}
   int[] pos={0};LinkedHashMap<String,Integer> sub=parseGroup(part,pos);
   if(sub==null){f.error="Cannot parse formula: "+s;return f;}
   for(Map.Entry<String,Integer> e:sub.entrySet())f.atoms.merge(e.getKey(),e.getValue()*mult,Integer::sum);
  }
  if(f.atoms.isEmpty())f.error="No elements found in: "+s;
  return f;
 }
 static int parseCharge(String ch){ch=ch.trim();if(ch.isEmpty())return 0;char last=ch.charAt(ch.length()-1);
  if(last=='+'||last=='-'){String n=ch.substring(0,ch.length()-1);int v=n.isEmpty()?1:Integer.parseInt(n);return last=='+'?v:-v;}
  return 0;}
 static LinkedHashMap<String,Integer> parseGroup(String s,int[] pos){
  LinkedHashMap<String,Integer> out=new LinkedHashMap<>();
  while(pos[0]<s.length()){
   char c=s.charAt(pos[0]);
   if(c==')'||c==']'||c=='}')break;
   if(c=='('||c=='['||c=='{'){
    pos[0]++;LinkedHashMap<String,Integer> sub=parseGroup(s,pos);
    if(sub==null||pos[0]>=s.length())return null;pos[0]++; // closing bracket
    int mult=readNum(s,pos);
    for(Map.Entry<String,Integer> e:sub.entrySet())out.merge(e.getKey(),e.getValue()*mult,Integer::sum);
   }else if(Character.isUpperCase(c)){
    int st=pos[0]++;if(pos[0]<s.length()&&Character.isLowerCase(s.charAt(pos[0])))pos[0]++;
    String sym=s.substring(st,pos[0]);
    if(Data.elBySymbol(sym)==null)return null;
    int n=readNum(s,pos);out.merge(sym,n,Integer::sum);
   }else return null;
  }
  return out;
 }
 static int readNum(String s,int[] pos){int st=pos[0];while(pos[0]<s.length()&&Character.isDigit(s.charAt(pos[0])))pos[0]++;
  return st==pos[0]?1:Integer.parseInt(s.substring(st,pos[0]));}
 static String atomSummary(Formula f){StringBuilder b=new StringBuilder();
  for(Map.Entry<String,Integer> e:f.atoms.entrySet()){if(b.length()>0)b.append(", ");b.append(e.getKey()).append(" × ").append(e.getValue());}
  return b.toString();}
 static String composition(String formula){
  Formula f=parseFormula(formula);if(f.error!=null)return f.error;
  double mr=f.molarMass();StringBuilder b=new StringBuilder();
  b.append(formatFormula(formula)).append("\nAtoms: ").append(atomSummary(f)).append("\nMr = ").append(Expr.fmt(round(mr,3))).append(" g/mol\n");
  for(Map.Entry<String,Integer> e:f.atoms.entrySet()){
   double part=Data.atomicMass(e.getKey())*e.getValue();
   b.append(e.getKey()).append(": ").append(Expr.fmt(round(part/mr*100,2))).append("% by mass\n");}
  return b.toString().trim();
 }
 static double round(double v,int dp){double k=Math.pow(10,dp);return Math.round(v*k)/k;}
 // Empirical formula from element masses or percentages: input like "C:40, H:6.7, O:53.3"
 static String empirical(String input,boolean percent){
  try{
   LinkedHashMap<String,Double> moles=new LinkedHashMap<>();
   for(String part:input.split(",")){String[] kv=part.split(":");String sym=kv[0].trim();
    sym=sym.substring(0,1).toUpperCase(Locale.US)+sym.substring(1).toLowerCase(Locale.US);
    double amt=Double.parseDouble(kv[1].trim());double ar=Data.atomicMass(sym);
    if(Double.isNaN(ar))return "Unknown element: "+sym;
    moles.put(sym,amt/ar);}
   double min=Collections.min(moles.values());
   LinkedHashMap<String,Double> ratio=new LinkedHashMap<>();
   for(Map.Entry<String,Double> e:moles.entrySet())ratio.put(e.getKey(),e.getValue()/min);
   for(int mult=1;mult<=12;mult++){
    boolean ok=true;StringBuilder b=new StringBuilder();
    for(Map.Entry<String,Double> e:ratio.entrySet()){double v=e.getValue()*mult;
     if(Math.abs(v-Math.rint(v))>0.08){ok=false;break;}
     b.append(e.getKey());long n=Math.round(v);if(n>1)b.append(subscript(String.valueOf(n)));}
    if(ok)return "Mole ratio: "+ratioText(moles)+"\nEmpirical formula: "+b;
   }
   return "Mole ratio: "+ratioText(moles)+"\nNo small whole-number ratio found — check the data.";
  }catch(Exception e){return "Use format C:40, H:6.7, O:53.3";}
 }
 static String ratioText(LinkedHashMap<String,Double> moles){StringBuilder b=new StringBuilder();
  for(Map.Entry<String,Double> e:moles.entrySet()){if(b.length()>0)b.append(", ");b.append(e.getKey()).append(" ").append(Expr.fmt(round(e.getValue(),4))).append(" mol");}
  return b.toString();}
 static String subscript(String digits){String sub="₀₁₂₃₄₅₆₇₈₉";StringBuilder b=new StringBuilder();
  for(char c:digits.toCharArray())b.append(Character.isDigit(c)?sub.charAt(c-'0'):c);return b.toString();}
 static String superscript(String s){String sup="⁰¹²³⁴⁵⁶⁷⁸⁹";StringBuilder b=new StringBuilder();
  for(char c:s.toCharArray()){if(Character.isDigit(c))b.append(sup.charAt(c-'0'));else if(c=='+')b.append('⁺');else if(c=='-')b.append('⁻');else b.append(c);}return b.toString();}
 // Pretty-print a formula/equation: subscripts after element or ), superscript charges, arrows.
 static String formatFormula(String s){
  if(s==null)return "";
  s=s.replace("<=>","⇌").replace("<->","⇌").replace("->","→").replace("=>","→");
  StringBuilder out=new StringBuilder();int i=0;
  while(i<s.length()){
   char c=s.charAt(i);
   if(c=='^'){int j=i+1;while(j<s.length()&&(Character.isDigit(s.charAt(j))||s.charAt(j)=='+'||s.charAt(j)=='-'))j++;
    out.append(superscript(s.substring(i+1,j)));i=j;continue;}
   if(Character.isDigit(c)){
    int j=i;while(j<s.length()&&Character.isDigit(s.charAt(j)))j++;
    String num=s.substring(i,j);
    char prev=out.length()>0?out.charAt(out.length()-1):' ';
    boolean chargeAfter=(j<s.length()&&(s.charAt(j)=='+'||s.charAt(j)=='-'))&&(Character.isLetter(prev)||prev==')');
    if(chargeAfter){out.append(superscript(num+s.charAt(j)));i=j+1;continue;}
    if(Character.isLetter(prev)||prev==')'||prev==']')out.append(subscript(num));else out.append(num);
    i=j;continue;}
   if((c=='+'||c=='-')&&i>0&&(Character.isLetter(s.charAt(i-1))||s.charAt(i-1)==')')
       &&(i+1>=s.length()||s.charAt(i+1)==' '||s.charAt(i+1)=='+')){
    // single charge directly after species, e.g. Na+ at end or before space-plus; keep spaced + as operator
    if(i+1>=s.length()){out.append(superscript(String.valueOf(c)));i++;continue;}
   }
   out.append(c);i++;
  }
  return out.toString();
 }
 static class Balance{boolean ok=false;String equation="",message="";int[] coeffs;String[] species;boolean[] product;}
 static Balance balance(String input){
  Balance r=new Balance();
  try{
   String s=input.trim().replace("⇌","->").replace("<=>","->").replace("→","->").replace("=>","->");
   String[] sides=s.split("->|=",2);
   if(sides.length<2){r.message="Write reactants -> products, e.g. CH4 + O2 -> CO2 + H2O";return r;}
   List<String> species=new ArrayList<>();List<Boolean> prod=new ArrayList<>();
   for(int side=0;side<2;side++){
    for(String raw:splitSpecies(sides[side])){
     String sp=raw.trim();if(sp.isEmpty())continue;
     // strip leading coefficient (we recompute) and trailing state/conditions in brackets with words
     sp=sp.replaceFirst("^\\d+\\s*","");
     species.add(sp);prod.add(side==1);
    }
   }
   int n=species.size();if(n<2){r.message="Need at least one reactant and one product.";return r;}
   List<Formula> forms=new ArrayList<>();LinkedHashSet<String> elements=new LinkedHashSet<>();boolean anyCharge=false;
   for(String sp:species){Formula f=parseFormula(sp);
    if(f.error!=null){r.message=f.error+" (in "+sp+")";return r;}
    forms.add(f);elements.addAll(f.atoms.keySet());if(f.charge!=0)anyCharge=true;}
   List<String> els=new ArrayList<>(elements);
   int rows=els.size()+(anyCharge?1:0);
   double[][] a=new double[rows][n];
   for(int j=0;j<n;j++){double sign=prod.get(j)?-1:1;
    for(int i2=0;i2<els.size();i2++)a[i2][j]=sign*forms.get(j).atoms.getOrDefault(els.get(i2),0);
    if(anyCharge)a[rows-1][j]=sign*forms.get(j).charge;}
   double[] sol=nullspace(a,rows,n);
   if(sol==null){r.message="No balance exists for this equation as written. Check the formulae.";return r;}
   int[] coeffs=toIntegers(sol);
   if(coeffs==null){r.message="Could not find whole-number coefficients. Check the formulae.";return r;}
   // Verify exactly before claiming balanced.
   for(int i2=0;i2<els.size();i2++){long left=0,right=0;
    for(int j=0;j<n;j++){long v=(long)coeffs[j]*forms.get(j).atoms.getOrDefault(els.get(i2),0);if(prod.get(j))right+=v;else left+=v;}
    if(left!=right){r.message="Verification failed for "+els.get(i2)+" ("+left+" vs "+right+"). Not balanced.";return r;}}
   if(anyCharge){long left=0,right=0;for(int j=0;j<n;j++){long v=(long)coeffs[j]*forms.get(j).charge;if(prod.get(j))right+=v;else left+=v;}
    if(left!=right){r.message="Atoms balance but charge does not ("+left+" vs "+right+").";return r;}}
   StringBuilder eq=new StringBuilder();
   for(int side=0;side<2;side++){if(side==1)eq.append(" → ");boolean first=true;
    for(int j=0;j<n;j++){if(prod.get(j)!=(side==1))continue;if(!first)eq.append(" + ");first=false;
     if(coeffs[j]>1)eq.append(coeffs[j]);eq.append(formatFormula(species.get(j)));}}
   r.ok=true;r.equation=eq.toString();r.coeffs=coeffs;
   r.species=species.toArray(new String[0]);r.product=new boolean[n];
   for(int j=0;j<n;j++)r.product[j]=prod.get(j);
   r.message="Verified: every element"+(anyCharge?" and total charge":"")+" is equal on both sides.";
   return r;
  }catch(Exception e){r.message="Could not balance: "+e.getMessage();return r;}
 }
 // Split on '+' that separates species (not charge +). Charge + is attached: Na+ , Ca2+ followed by space+ or end handled by regex lookahead.
 static List<String> splitSpecies(String side){
  List<String> out=new ArrayList<>();StringBuilder cur=new StringBuilder();
  for(int i=0;i<side.length();i++){char c=side.charAt(i);
   if(c=='+'){
    String rest=side.substring(i+1);
    boolean spacedBefore=i>0&&side.charAt(i-1)==' ';
    boolean spacedAfter=rest.startsWith(" ");
    if(spacedBefore||spacedAfter){out.add(cur.toString());cur.setLength(0);continue;}
   }
   cur.append(c);
  }
  out.add(cur.toString());return out;
 }
 // One null-space vector of a (rows x n), or null if only trivial / underdetermined beyond 1 dim handled by free var choice.
 static double[] nullspace(double[][] a,int rows,int n){
  double[][] m=new double[rows][n];
  for(int i=0;i<rows;i++)System.arraycopy(a[i],0,m[i],0,n);
  int[] pivotCol=new int[rows];Arrays.fill(pivotCol,-1);
  int r=0;
  for(int c=0;c<n&&r<rows;c++){
   int piv=-1;double best=1e-9;
   for(int i=r;i<rows;i++)if(Math.abs(m[i][c])>best){best=Math.abs(m[i][c]);piv=i;}
   if(piv<0)continue;
   double[] tmp=m[r];m[r]=m[piv];m[piv]=tmp;
   double d=m[r][c];for(int j=0;j<n;j++)m[r][j]/=d;
   for(int i=0;i<rows;i++){if(i!=r&&Math.abs(m[i][c])>1e-12){double f=m[i][c];for(int j=0;j<n;j++)m[i][j]-=f*m[r][j];}}
   pivotCol[r]=c;r++;
  }
  boolean[] isPivot=new boolean[n];for(int pc:pivotCol)if(pc>=0)isPivot[pc]=true;
  List<Integer> free=new ArrayList<>();for(int c=0;c<n;c++)if(!isPivot[c])free.add(c);
  if(free.isEmpty())return null;
  // Try each free variable (and all-ones combo) to find an all-positive solution.
  for(int attempt=0;attempt<=free.size();attempt++){
   double[] x=new double[n];
   for(int f:free)x[f]=(attempt==free.size()||free.get(attempt)==f)?1:0;
   for(int i=0;i<rows;i++){int pc=pivotCol[i];if(pc<0)continue;double sum=0;
    for(int f:free)sum+=m[i][f]*x[f];x[pc]=-sum;}
   boolean pos=true;for(double v:x)if(v<1e-9)pos=false;
   if(pos)return x;
   boolean neg=true;for(double v:x)if(v>-1e-9)neg=false;
   if(neg){for(int i=0;i<n;i++)x[i]=-x[i];return x;}
  }
  return null;
 }
 static int[] toIntegers(double[] x){
  for(int den=1;den<=2000;den++){
   double scale=den/x[0];boolean ok=true;int[] out=new int[x.length];
   for(int i=0;i<x.length;i++){double v=x[i]*scale;long rv=Math.round(v);
    if(rv<=0||Math.abs(v-rv)>1e-6){ok=false;break;}out[i]=(int)rv;}
   if(ok){int g=0;for(int v:out)g=gcd(g,v);if(g>1)for(int i=0;i<out.length;i++)out[i]/=g;return out;}
  }
  return null;
 }
 static int gcd(int a,int b){a=Math.abs(a);b=Math.abs(b);while(b!=0){int t=a%b;a=b;b=t;}return a==0?1:a;}
}
