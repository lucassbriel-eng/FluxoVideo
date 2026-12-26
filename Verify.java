package br.app.radiocel;
import java.util.*;
public class Verify{
 public static void main(String[] args){
  HashSet<String> ids=new HashSet<>();
  for(Catalog.Station s:Catalog.stations){
   assert ids.add(s.id)&&Catalog.cleanURL(s.url)!=null:s.name;
   assert Catalog.match(s.name)==Catalog.index(s.id):s.name;
   assert Catalog.match(s.freq)==Catalog.index(s.id):s.freq;
  }
  assert ids.size()==30;
  assert Catalog.match("tocar portal de Corinto")==Catalog.index("portal");
  assert Catalog.match("evangélica")==Catalog.index("107fm");
  assert Catalog.match("melodia gospel")==Catalog.index("melodia-pr");
  assert Catalog.match("rádio TMC")==-1;
  assert Catalog.match("TMC São Paulo")==Catalog.index("tmc-sp");
  assert Catalog.match("desconhecida")==-1;
  assert Catalog.cleanURL("http://example.org/x")==null;
  assert Catalog.cleanURL("https://user@example.org/")==null;
  System.out.println("OK: 30 ids, 30 nomes, 30 frequências, aliases e URLs");
 }
}
