package aeonics.util;

import java.util.ArrayList;
import java.util.Locale;
import java.util.WeakHashMap;

/**
 * Simple fast alternatives to regular String operations
 */
public class StringUtils
{
	/**
	 * Splits the input string at the specified delimiter.
	 * This method is similar to <code>String.split()</code> but does not use regex.
	 * Any empty trailing parts are removed from the returning array.
	 * @param input the input string
	 * @param delimiter the delimiter
	 * @return the sliced string parts
	 */
	public static String[] split(String input, String delimiter)
	{
		ArrayList<String> parts = new ArrayList<>();
		
		int i = 0, mark = 0;
		while( (i = input.indexOf(delimiter, mark)) != -1 )
		{
			parts.add(input.substring(mark, i));
			mark = i+delimiter.length();
		}
		parts.add(input.substring(mark));
		
		// remove trailing empty values to mimick String.split()
		for( i = parts.size()-1; i >= 0; i-- )
			if( parts.get(i).isEmpty() )
				parts.remove(i);
		
		return parts.toArray(new String[0]);
	}
	
	/**
	 * Performs a substitution of all tokens in the original text with the provided values in order.
	 * If some tokens do not have a matching value, they are replaced by an empty string.
	 * @param text the original text
	 * @param token the token to replace
	 * @param values the values to substitute
	 * @return the substituted text
	 */
	public static String substitute(String text, String token, String... values)
	{
		if( text == null || text.isEmpty() ) return "";
		if( token == null || token.isEmpty() ) return text;
		
		StringBuilder b = new StringBuilder(text.length());
		
		int i = 0, mark = 0, v = 0;
		while( (i = text.indexOf(token, mark)) != -1 )
		{
			b.append(text, mark, i);
			if( values.length > v )
			{
				b.append(values[v]);
				v++;
			}
			mark = i+token.length();
		}
		b.append(text, mark, text.length());
		
		return b.toString();
	}
	
	/**
	 * The Class<?> cache for toLowerCase
	 */
	private static WeakHashMap<Class<?>, String> c1 = new WeakHashMap<>();
	
	/**
	 * Converts the provided class's simple name to lowercase
	 * @param clazz the class instance
	 * @return the lower case class name
	 */
	public static String toLowerCase(Class<?> clazz)
	{
		if( clazz == null ) return "";
		
		String s = c1.get(clazz);
		if( s == null )
		{
			s = clazz.getName().toLowerCase(Locale.ROOT);
			c1.put(clazz, s);
		}
		return s;
	}
	
	/**
	 * The String cache for toLowerCase
	 */
	private static WeakHashMap<String, String> c2 = new WeakHashMap<>();
	
	/**
	 * Converts the provided string to lowercase
	 * @param string the input string
	 * @return the lower case of the input string
	 */
	public static String toLowerCase(String string)
	{
		if( string == null || string.isEmpty() ) return "";
		
		String s = c2.get(string);
		if( s == null )
		{
			s = string.toLowerCase(Locale.ROOT);
			c2.put(string, s);
		}
		return s;
	}
	
	/**
	 * Checks if the subject matches the pattern.
	 * <p>The subject and pattern are sequence of possibly multiple words separated by a boundary character. The following rules apply:</p>
	 * <ul><li>The subject word boundary character is either '.' or '/'.</li> 
	 * <li>The pattern word wildcard character is either '+' or '*'.</li>
	 * <li>The pattern global wildcard character is '#'.</li>
	 * <li>The pattern can be inverted with a single leading '!' character.</li>
	 * <li>Both the subject and pattern are trimmed from leading and trailing word boundary or space characters.</li>
	 * <li>In the pattern, if some characters follow a word wildcard, they are ignored until the next word. 
	 * If some characters follow a global wildcard, they are ignored overall.
	 * If multiple wildcard characters follow each other, they are ignored.</li>
	 * <li>If any of the subject or pattern is null, then it is never a match</li>
	 * <li>An empty word is valid except at the beginning or the end in which case they are trimmed.</li>
	 * </ul>
	 * @param subject the subject to match
	 * @param pattern the matching rule
	 * @return true if the subject matches the pattern
	 */
	public static boolean simplePathMatches(String pattern, String subject)
	{
		int pattern_index = 0, subject_index = 0;
		
		// ====================
		// 1. check if we should invert the pattern
		boolean invert = false;
		if( pattern != null && pattern.length() > 0 && pattern.charAt(0) == '!' ) { pattern_index = 1; invert = true; }
		
		// ====================
		// 2. in case any of them are null or empty
		if( pattern == null || subject == null ) return false;
		int pattern_size = pattern.length(), subject_size = subject.length();
		if( pattern_size == pattern_index ) return (invert ? subject_size > 0 : subject_size == 0);
		
		char p, s;
		
		// ====================
		// 3. skip leading word separators or spaces
		for( ; pattern_index < pattern_size; pattern_index++ )
		{
			p = pattern.charAt(pattern_index);
			if( p != '.' && p != '/' && p != ' ' )
				break;
		}
		for( ; subject_index < subject_size; subject_index++ )
		{
			s = subject.charAt(subject_index);
			if( s != '.' && s != '/' && s != ' ' )
				break;
		}
		
		// ====================
		// 4. skip trailing word separators or spaces
		for( ; pattern_index < pattern_size; pattern_size-- )
		{
			p = pattern.charAt(pattern_size-1);
			if( p != '.' && p != '/' && p != ' ' )
				break;
		}
		for( ; subject_index < subject_size; subject_size-- )
		{
			s = subject.charAt(subject_size-1);
			if( s != '.' && s != '/' && s != ' ' )
				break;
		}
		
		// ====================
		// 5. quick checks
		if( pattern_size == pattern_index ) return (invert ? subject_size > 0 : subject_size == 0);
		if( pattern_size == subject_size && pattern.equals(subject) ) return (invert ? false : true);
		
		for( ; pattern_index < pattern_size && subject_index < subject_size; subject_index++ )
		{
			p = pattern.charAt(pattern_index);
			s = subject.charAt(subject_index);
			
			// ====================
			// 6. pattern has global wildcard -> match
			if( p == '#' ) return (invert ? false : true);
			
			// ====================
			// 7. pattern has word wildcard -> skip subject word and remaining pattern if needed
			if( p == '+' || p == '*' )
			{
				for( ; pattern_index < pattern_size; pattern_index++ )
				{
					p = pattern.charAt(pattern_index);
					if( p == '.' || p == '/' )
						break;
					if( p == '#' ) return (invert ? false : true);
				}
				for( ; subject_index < subject_size; subject_index++ )
				{
					s = subject.charAt(subject_index);
					if( s == '.' || s == '/' )
						break;
				}
				subject_index--; // because will be ++ in the for loop
				continue;
			}
			
			// ====================
			// 8. check if both are at a word separator
			if( p == '.' || p == '/' )
			{
				if( s != '.' && s != '/' ) return (invert ? true : false);
				pattern_index++;
				continue;
			}
			
			// ====================
			// 9. check if current letter match
			if( s != p ) return (invert ? true : false);
			
			pattern_index++;
		}
		
		// ====================
		// 10. we did not match the entire subject
		if( subject_index < subject_size )
			return (invert ? true : false);
		
		// ====================
		// 11. we did not check the entire pattern
		if( pattern_index < pattern_size )
		{
			for( ; pattern_index < pattern_size; pattern_index++ )
			{
				p = pattern.charAt(pattern_index);
				if( p == '#' ) return (invert ? false : true);
				if( p == '+' || p == '*' )
				{
					for( ; pattern_index < pattern_size; pattern_index++ )
					{
						p = pattern.charAt(pattern_index);
						if( p == '.' || p == '/' )
							break;
						if( p == '#' ) return (invert ? false : true);
					}
					continue;
				}
				return (invert ? true : false);
			}
		}
		
		// ====================
		// 12. it is a match
		return (invert ? false : true);
	}
	
	/**
	 * Removes the specified characters from the front and end of the input string.
	 * @param input the input string
	 * @param trim all characters that shall be removed
	 * @return the trimmed string
	 */
	public static String trim(String input, char...trim)
	{
		if( input == null || input.isEmpty() ) return input;
		
		int start = 0, end = input.length();
		
		for( int i = 0; i < input.length(); i++ )
		{
			char s = input.charAt(i);
			char e = input.charAt(input.length()-i-1);
			for( int j = 0; j < trim.length; j++ )
			{
				char c = trim[j];
				if( s == c && start == i ) start++;
				if( e == c && end == input.length()-i) end--;
			}
			
			if( start >= end ) return "";
			if( start < i && end > input.length()-i ) break;
		}
		
		return input.substring(start, end);
	}
}
