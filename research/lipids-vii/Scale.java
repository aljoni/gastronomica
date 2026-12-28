/** Single refinement job. Keep numerical refusals distinct from successful predictions. */
final class Scale {
    public static void main(String[] args) {
        int n=Integer.parseInt(args[0]);
        double dt=Double.parseDouble(args[1]);
        if(n<20 || n%20!=0)throw new IllegalArgumentException("align initial band (multiples of 20)");
        try{ Crossing.run("base",n,dt,args.length==3 && !args[2].equals("standard"),args.length==3 && args[2].equals("fraction")); }
        catch(ArithmeticException ex){
            System.err.println("refused: "+ex.getMessage());
            System.exit(5);
        }
    }
}
